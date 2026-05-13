package com.veronika.meteo;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class AppLogic {
    public static class RiskCalculator {
        public static int calculateScore(int pressureDelta, double tempDelta, int humidity, int kp) {
            int score = 0;
            if (Math.abs(pressureDelta) >= 8) score += 2;
            if (Math.abs(tempDelta) > 10) score += 2;
            if (humidity >= 80) score += 1;
            if (kp >= 5) score += 2;
            return score;
        }

        public static Models.RiskLevel resolve(int score) {
            if (score <= 2) return Models.RiskLevel.LOW;
            if (score <= 5) return Models.RiskLevel.MEDIUM;
            return Models.RiskLevel.HIGH;
        }

        public static String recommendation(Models.RiskLevel level) {
            if (level == Models.RiskLevel.HIGH) return "Снизьте нагрузку, отдыхайте чаще и следите за давлением.";
            if (level == Models.RiskLevel.MEDIUM) return "Пейте воду, избегайте перегрузок и делайте перерывы.";
            return "Риск низкий. Поддерживайте обычный режим дня.";
        }
    }

    public static class AnalyticsManager {
        public static String buildInsight(List<Models.DiaryEntry> entries, AppDao dao, Models.WeatherData currentWeather) {
            MlModule.Result result = MlModule.trainAndEvaluate(entries, dao);
            if (!result.isReady) {
                return "Добавьте еще записей: ML-анализ активируется после 20 корректных записей.";
            }
            if (currentWeather == null) {
                return "ML-модель обучена. Недостаточно актуальной погоды для персонального прогноза.";
            }
            double probability = MlModule.predictBadDayProbability(result.model, currentWeather);
            StringBuilder message = new StringBuilder();
            message.append("ML: точность ").append(Math.round(result.accuracy * 100)).append("%, ")
                    .append("precision ").append(Math.round(result.precision * 100)).append("%, ")
                    .append("recall ").append(Math.round(result.recall * 100)).append("%.");
            if (probability >= result.baselineBadRate + 0.15) {
                message.append(" Ваш персональный риск выше среднего.");
            } else {
                message.append(" Персональный риск в пределах средней зоны.");
            }
            return message.toString();
        }

        public static String buildMlProfileSummary(List<Models.DiaryEntry> entries, AppDao dao) {
            MlModule.Result result = MlModule.trainAndEvaluate(entries, dao);
            if (!result.isReady) {
                return "ML-модуль: пока недостаточно данных. Нужно минимум 20 записей с погодой.";
            }
            int size = result.datasetSize;
            int train = result.trainSize;
            int test = result.testSize;
            String dominant = result.model.dominantFeatureName();
            return "ML-модуль активен. Датасет: " + size
                    + " (train " + train + ", test " + test + "). "
                    + "Точность " + Math.round(result.accuracy * 100) + "%, "
                    + "precision " + Math.round(result.precision * 100) + "%, "
                    + "recall " + Math.round(result.recall * 100) + "%. "
                    + "Главный персональный фактор: " + dominant + ".";
        }
    }

    public static class MlModule {
        private static final int MIN_DATASET_SIZE = 20;

        static class Sample {
            double pressureDelta;
            double tempDelta;
            double humidity;
            double kp;
            int labelBad;

            double[] asVector() {
                return new double[]{pressureDelta / 15.0, tempDelta / 15.0, humidity / 100.0, kp / 9.0};
            }
        }

        static class Model {
            double bias;
            double[] weights = new double[]{0, 0, 0, 0};

            double predictProbability(Sample sample) {
                return predictProbability(sample.asVector());
            }

            double predictProbability(double[] x) {
                double z = bias;
                for (int i = 0; i < weights.length; i++) {
                    z += weights[i] * x[i];
                }
                return 1.0 / (1.0 + Math.exp(-z));
            }

            String dominantFeatureName() {
                String[] names = {"скачки давления", "перепад температуры", "влажность", "магнитные бури"};
                int bestIndex = 0;
                double best = Math.abs(weights[0]);
                for (int i = 1; i < weights.length; i++) {
                    double current = Math.abs(weights[i]);
                    if (current > best) {
                        best = current;
                        bestIndex = i;
                    }
                }
                return names[bestIndex];
            }
        }

        static class Result {
            boolean isReady;
            int datasetSize;
            int trainSize;
            int testSize;
            double baselineBadRate;
            double accuracy;
            double precision;
            double recall;
            Model model;
        }

        public static Result trainAndEvaluate(List<Models.DiaryEntry> entries, AppDao dao) {
            List<Sample> dataset = prepareDataset(entries, dao);
            Result result = new Result();
            result.datasetSize = dataset.size();
            result.baselineBadRate = estimateBaseline(dataset);
            result.model = new Model();

            if (dataset.size() < MIN_DATASET_SIZE) {
                result.isReady = false;
                return result;
            }

            Collections.sort(dataset, Comparator.comparingDouble(s -> s.kp));
            int split = Math.max((int) (dataset.size() * 0.8), 1);
            if (split >= dataset.size()) split = dataset.size() - 1;

            List<Sample> train = dataset.subList(0, split);
            List<Sample> test = dataset.subList(split, dataset.size());
            result.trainSize = train.size();
            result.testSize = test.size();

            Model model = trainModel(train);
            result.model = model;
            evaluate(model, test, result);
            result.isReady = true;
            return result;
        }

        public static double predictBadDayProbability(Model model, Models.WeatherData weather) {
            if (model == null || weather == null) return 0.0;
            Sample s = new Sample();
            s.pressureDelta = Math.abs(weather.pressure - 742);
            s.tempDelta = Math.abs(weather.tempDelta);
            s.humidity = weather.humidity;
            s.kp = weather.kpIndex;
            return model.predictProbability(s);
        }

        private static List<Sample> prepareDataset(List<Models.DiaryEntry> entries, AppDao dao) {
            List<Sample> dataset = new java.util.ArrayList<>();
            for (Models.DiaryEntry entry : entries) {
                Models.WeatherData weather = dao.getWeatherById(entry.weatherDataId);
                if (weather == null) continue;
                if (weather.humidity < 0 || weather.humidity > 100) continue;
                if (weather.kpIndex < 0 || weather.kpIndex > 9) continue;

                Sample s = new Sample();
                s.pressureDelta = Math.abs(weather.pressure - 742);
                s.tempDelta = Math.abs(weather.tempDelta);
                s.humidity = weather.humidity;
                s.kp = weather.kpIndex;
                s.labelBad = "Плохо".equals(entry.wellbeing) ? 1 : 0;
                dataset.add(s);
            }
            return dataset;
        }

        private static Model trainModel(List<Sample> train) {
            Model model = new Model();
            double learningRate = 0.35;
            int epochs = 320;

            for (int epoch = 0; epoch < epochs; epoch++) {
                double gradBias = 0.0;
                double[] gradW = new double[4];

                for (Sample sample : train) {
                    double[] x = sample.asVector();
                    double prediction = model.predictProbability(x);
                    double error = prediction - sample.labelBad;
                    gradBias += error;
                    for (int i = 0; i < gradW.length; i++) {
                        gradW[i] += error * x[i];
                    }
                }
                double n = Math.max(train.size(), 1);
                model.bias -= learningRate * gradBias / n;
                for (int i = 0; i < model.weights.length; i++) {
                    model.weights[i] -= learningRate * gradW[i] / n;
                }
            }
            return model;
        }

        private static void evaluate(Model model, List<Sample> test, Result out) {
            if (test.isEmpty()) {
                out.accuracy = 0;
                out.precision = 0;
                out.recall = 0;
                return;
            }

            int tp = 0, tn = 0, fp = 0, fn = 0;
            for (Sample sample : test) {
                int predicted = model.predictProbability(sample) >= 0.5 ? 1 : 0;
                int actual = sample.labelBad;
                if (predicted == 1 && actual == 1) tp++;
                else if (predicted == 0 && actual == 0) tn++;
                else if (predicted == 1) fp++;
                else fn++;
            }
            int total = tp + tn + fp + fn;
            out.accuracy = total == 0 ? 0 : (tp + tn) / (double) total;
            out.precision = (tp + fp) == 0 ? 0 : tp / (double) (tp + fp);
            out.recall = (tp + fn) == 0 ? 0 : tp / (double) (tp + fn);
        }

        private static double estimateBaseline(List<Sample> dataset) {
            if (dataset.isEmpty()) return 0.0;
            int bad = 0;
            for (Sample sample : dataset) {
                bad += sample.labelBad;
            }
            return bad / (double) dataset.size();
        }
    }
}

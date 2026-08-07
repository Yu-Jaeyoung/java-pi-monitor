public class Main {

    public static void main(String[] args) {

        TemperatureReader reader = new FixedTemperatureReader(72.5);

        TemperatureEvaluator evaluator = new TemperatureEvaluator();

        double temperature = reader.read();

        SystemStatus status = evaluator.evaluate(temperature);

        System.out.printf("CPU Temperature: %.1f°C%n", temperature);

        System.out.println("Status: " + status);
    }
}
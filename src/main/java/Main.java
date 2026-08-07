public class Main {
    public static void main(String[] args) {
        TemperatureEvaluator evaluator = new TemperatureEvaluator();

        double temperature = 72.5;

        SystemStatus status = evaluator.evaluate(temperature);

        System.out.println("CPU Temperature: " + temperature + "°C");
        System.out.println("Status: " + status);
    }
}

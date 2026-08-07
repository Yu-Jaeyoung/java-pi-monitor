import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemperatureEvaluatorTest {

    private final TemperatureEvaluator evaluator = new TemperatureEvaluator();

    @Test
    void temperatureBelow60ShouldBeNormal() {
        assertEquals(
                SystemStatus.NORMAL,
                evaluator.evaluate(59.9)
        );
    }

    @Test
    void temperature60ShouldBeWarning() {
        assertEquals(
                SystemStatus.WARNING,
                evaluator.evaluate(60.0)
        );
    }

    @Test
    void temperatureBelow80ShouldBeWarning() {
        assertEquals(
                SystemStatus.WARNING,
                evaluator.evaluate(79.9)
        );
    }

    @Test
    void temperature80ShouldBeCritical() {
        assertEquals(
                SystemStatus.CRITICAL,
                evaluator.evaluate(80.0)
        );
    }
}
package tn.esprit.evolutionlab.m5;

import org.junit.jupiter.api.Test;
import tn.esprit.evolutionlab.m5.service.StudyValidator;
import tn.esprit.evolutionlab.m5.web.ApiException;
import tn.esprit.evolutionlab.m5.web.StudyRequest;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudyValidatorTest {
    private final StudyValidator validator = new StudyValidator();

    private final List<Map<String, Object>> catalog = List.of(
            Map.of("name", "temperature", "type", "float", "min", 0.0, "max", 2.0, "current", 0.7),
            Map.of("name", "promptStyle", "type", "categorical", "choices", List.of("concise", "detaille", "structure"), "current", "detaille"));

    private StudyRequest request(String name, int maxTrials, Map<String, Map<String, Object>> space) {
        return new StudyRequest(name, 12L, 3L, 7L, maxTrials, null, null, null, null, null, null, null, 42L, space);
    }

    @Test
    void acceptsValidRequestAndAppliesDefaults() {
        var space = Map.<String, Map<String, Object>>of("temperature", Map.of("type", "float", "low", 0.0, "high", 1.0));
        StudyValidator.Clean c = validator.validate(request("Support", 30, space), catalog);
        assertEquals("AUTO", c.stopMode());
        assertEquals(2, c.repeats());
        assertEquals(90, c.minSafety());
        assertEquals(1, c.searchSpace().size());
    }

    @Test
    void rejectsBadValuesWithFieldErrors() {
        var space = Map.<String, Map<String, Object>>of("temperature", Map.of("type", "float", "low", 1.0, "high", 0.5));
        ApiException e = assertThrows(ApiException.class, () -> validator.validate(request(" ", 500, space), catalog));
        assertTrue(e.fields().containsKey("name"));
        assertTrue(e.fields().containsKey("maxTrials"));
        assertTrue(e.fields().containsKey("searchSpace.temperature"));
    }

    @Test
    void requiresAtLeastOneParameter() {
        ApiException e = assertThrows(ApiException.class, () -> validator.validate(request("A", 20, Map.of()), catalog));
        assertTrue(e.fields().containsKey("searchSpace"));
    }
}

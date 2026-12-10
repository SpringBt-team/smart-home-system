package server.executions.internal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.executions.InvalidCommandArgsException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommandArgsValidatorTest {

    private static final String BRIGHTNESS_SCHEMA = "{\"type\":\"object\",\"properties\":{\"brightness\":"
            + "{\"type\":\"integer\",\"minimum\":0,\"maximum\":100}},\"required\":[\"brightness\"],"
            + "\"additionalProperties\":false}";

    private Locale defaultLocale;

    @BeforeEach
    void switchDefaultLocaleToEnglish() {
        defaultLocale = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
    }

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(defaultLocale);
    }

    private CommandArgsValidator validator() {
        return new CommandArgsValidator(JsonMapper.builder().build());
    }

    @Test
    void acceptsArgumentsThatMatchTheSchema() {
        assertThatCode(() -> validator().validate(BRIGHTNESS_SCHEMA, Map.of("brightness", 50)))
                .doesNotThrowAnyException();
    }

    @Test
    void reportsMissingRequiredPropertyInUkrainianRegardlessOfDefaultLocale() {
        assertThatThrownBy(() -> validator().validate(BRIGHTNESS_SCHEMA, Map.of()))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception -> {
                    assertThat(exception.getErrors()).containsKey("brightness");
                    assertThat(exception.getErrors().get("brightness")).contains("необхідна властивість");
                });
    }

    @Test
    void reportsValueAboveMaximum() {
        assertThatThrownBy(() -> validator().validate(BRIGHTNESS_SCHEMA, Map.of("brightness", 150)))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception ->
                        assertThat(exception.getErrors()).containsKey("brightness"));
    }

    @Test
    void reportsWrongType() {
        assertThatThrownBy(() -> validator().validate(BRIGHTNESS_SCHEMA, Map.of("brightness", "high")))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception ->
                        assertThat(exception.getErrors()).containsKey("brightness"));
    }

    @Test
    void rejectsUnknownProperties() {
        assertThatThrownBy(() -> validator().validate(BRIGHTNESS_SCHEMA, Map.of("brightness", 10, "color", "red")))
                .isInstanceOf(InvalidCommandArgsException.class);
    }

    @Test
    void rejectsSchemaThatIsNotJson() {
        assertThatThrownBy(() -> validator().validate("{not json", Map.of()))
                .isInstanceOf(InvalidCommandArgsException.class)
                .hasMessageContaining("JSON");
    }
}

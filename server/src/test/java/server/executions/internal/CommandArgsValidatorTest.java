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
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of("brightness", 50);

        assertThatCode(() -> validator.validate(BRIGHTNESS_SCHEMA, args))
                .doesNotThrowAnyException();
    }

    @Test
    void reportsMissingRequiredPropertyInUkrainianRegardlessOfDefaultLocale() {
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of();

        assertThatThrownBy(() -> validator.validate(BRIGHTNESS_SCHEMA, args))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception -> {
                    assertThat(exception.getErrors()).containsKey("brightness");
                    assertThat(exception.getErrors().get("brightness")).contains("необхідна властивість");
                });
    }

    @Test
    void reportsValueAboveMaximum() {
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of("brightness", 150);

        assertThatThrownBy(() -> validator.validate(BRIGHTNESS_SCHEMA, args))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception ->
                        assertThat(exception.getErrors()).containsKey("brightness"));
    }

    @Test
    void reportsWrongType() {
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of("brightness", "high");

        assertThatThrownBy(() -> validator.validate(BRIGHTNESS_SCHEMA, args))
                .isInstanceOfSatisfying(InvalidCommandArgsException.class, exception ->
                        assertThat(exception.getErrors()).containsKey("brightness"));
    }

    @Test
    void rejectsUnknownProperties() {
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of("brightness", 10, "color", "red");

        assertThatThrownBy(() -> validator.validate(BRIGHTNESS_SCHEMA, args))
                .isInstanceOf(InvalidCommandArgsException.class);
    }

    @Test
    void rejectsSchemaThatIsNotJson() {
        CommandArgsValidator validator = validator();
        Map<String, Object> args = Map.of();

        assertThatThrownBy(() -> validator.validate("{not json", args))
                .isInstanceOf(InvalidCommandArgsException.class)
                .hasMessageContaining("JSON");
    }
}

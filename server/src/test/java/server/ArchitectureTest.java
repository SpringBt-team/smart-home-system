package server;

import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;

import java.util.List;

import static com.tngtech.archunit.lang.SimpleConditionEvent.violated;
import static com.tngtech.archunit.lang.SimpleConditionEvent.satisfied;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "server", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private ArchitectureTest() {
    }

    @ArchTest
    static final ArchRule controllersDoNotDependOnEntities = noClasses()
            .that().haveSimpleNameEndingWith("Controller")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class)
            .because("controllers must work with DTOs, not JPA entities");

    @ArchTest
    static final ArchRule servicesDoNotReturnEntities = methods()
            .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Service")
            .and().areDeclaredInClassesThat().areNotAnnotations()
            .and().arePublic().or().arePackagePrivate()
            .should(notReturnEntities())
            .because("services must return DTOs, not JPA entities");

    private static final List<String> KNOWN_EXCEPTIONS = List.of(
            "server.users.UserService.getUser",
            "server.ai.ImageAnalysisService.");

    private static ArchCondition<JavaMethod> notReturnEntities() {
        return new ArchCondition<>("not return @Entity classes") {
            @Override
            public void check(JavaMethod method, com.tngtech.archunit.lang.ConditionEvents events) {
                boolean known = KNOWN_EXCEPTIONS.stream().anyMatch(method.getFullName()::startsWith);
                boolean leaks = !known && method.getReturnType().getAllInvolvedRawTypes().stream()
                        .anyMatch(type -> type.isAnnotatedWith(Entity.class));
                if (leaks) {
                    events.add(violated(method, method.getFullName() + " returns an entity"));
                } else {
                    events.add(satisfied(method, method.getFullName()));
                }
            }
        };
    }
}

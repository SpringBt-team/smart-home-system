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
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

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
    static final ArchRule controllersDoNotDependOnRepositories = noClasses()
            .that().haveSimpleNameEndingWith("Controller")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
            .because("controllers must go through the service layer");

    @ArchTest
    static final ArchRule servicesDoNotDependOnControllers = noClasses()
            .that().haveSimpleNameEndingWith("Service")
            .or().haveSimpleNameEndingWith("ServiceImpl")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Controller")
            .because("the dependency direction is controller -> service -> repository");

    @ArchTest
    static final ArchRule repositoriesDoNotDependOnServices = noClasses()
            .that().haveSimpleNameEndingWith("Repository")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Service")
            .because("repositories only access data");

    @ArchTest
    static final ArchRule noFieldInjection = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule noStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule servicesDoNotReturnEntities = methods()
            .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Service")
            .and().areDeclaredInClassesThat().areNotAnnotations()
            .and().arePublic().or().arePackagePrivate()
            .should(notReturnEntities())
            .because("services must return DTOs, not JPA entities");

    private static final List<String> KNOWN_EXCEPTIONS = List.of("server.users.UserService.getUser");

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

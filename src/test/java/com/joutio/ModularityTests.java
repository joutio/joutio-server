package com.joutio;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.members;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.jmolecules.archunit.JMoleculesDddRules;
import org.jmolecules.ddd.types.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(JoutioApplication.class);
    private final JavaClasses classes = new ClassFileImporter().importPackages("com.joutio");

    @Test
    void modulesRespectTheirBoundaries() {
        modules.verify();
    }

    @Test
    void aggregatesFollowTheDddRules() {
        JMoleculesDddRules.all().check(classes);
    }

    /** What the compiler generates (lambdas, switches) is synthetic. */
    @Test
    void aggregatesKeepTheirRulesInValueObjects() {
        members().that().areDeclaredInClassesThat().areAssignableTo(Entity.class)
                .and().doNotHaveModifier(JavaModifier.SYNTHETIC)
                .should().notHaveModifier(JavaModifier.STATIC)
                .check(classes);
    }

    @Test
    void writesTheModuleDocumentation() {
        new Documenter(modules).writeDocumentation();
    }
}

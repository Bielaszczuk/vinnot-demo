package com.vinnot.admin.infrastructure.web.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import com.vinnot.wine.infrastructure.web.request.CreateWineRequest;
import com.vinnot.wine.infrastructure.web.request.UpdateWineRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

class WineAdminRequestVintageTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    /**
     * The 1900 floor is a catalog rule answered as {@code INVALID_VINTAGE} by the handlers (only for a changed vintage
     * on update), so the request records must not reject an earlier year first with the generic {@code E1001}.
     */
    @Test
    void leavesTheVintageFloorToTheCatalogRuleOnEveryWineWriteRequest() {
        for (Class<?> request : List.of(CreateWineAdminRequest.class, UpdateWineAdminRequest.class,
                CreateWineRequest.class, UpdateWineRequest.class)) {
            assertThat(validator.validateValue(request, "vintage", 1850)).as(request.getSimpleName()).isEmpty();
            assertThat(validator.validateValue(request, "vintage", 2101)).as(request.getSimpleName()).hasSize(1);
        }
    }

    @Test
    void acceptsTheCatalogMinimumVintageAndNoVintage() {
        assertThat(validator.validateValue(CreateWineAdminRequest.class, "vintage", 1900)).isEmpty();
        assertThat(validator.validateValue(UpdateWineAdminRequest.class, "vintage", null)).isEmpty();
    }
}

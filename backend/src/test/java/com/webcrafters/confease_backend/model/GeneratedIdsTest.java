package com.webcrafters.confease_backend.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The controllers save request bodies straight into the database. If a body could set a generated
 * id, save() would overwrite that existing row (another user's account, paper or payment) instead
 * of adding a new one. So the ids are sent in responses but never read from requests.
 */
class GeneratedIdsTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void noEntityTakesItsGeneratedIdFromARequestBody() throws Exception {
        List<String> checked = new ArrayList<>();
        for (Class<?> entity : entities()) {
            Field id = Arrays.stream(entity.getDeclaredFields())
                    .filter(f -> f.isAnnotationPresent(Id.class) && f.isAnnotationPresent(GeneratedValue.class))
                    .findFirst().orElse(null);
            if (id == null) {
                continue;
            }
            Object parsed = mapper.readValue("{\"" + id.getName() + "\": 99}", entity);
            id.setAccessible(true);
            assertThat(id.get(parsed)).as(entity.getSimpleName() + "." + id.getName()).isNull();
            checked.add(entity.getSimpleName());
        }
        assertThat(checked).contains("User", "Paper", "Registration", "Payment", "Review");
    }

    @Test
    void theIdIsStillInTheResponse() throws Exception {
        User user = new User();
        user.setUser_id(6L);
        assertThat(mapper.writeValueAsString(user)).contains("\"user_id\":6");
    }

    private static List<Class<?>> entities() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
        List<Class<?>> classes = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(User.class.getPackageName())) {
            classes.add(Class.forName(definition.getBeanClassName()));
        }
        return classes;
    }
}

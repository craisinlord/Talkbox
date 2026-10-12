package com.craisinlord.talkbox.core.markup;

import java.util.Map;
import java.util.Optional;

@FunctionalInterface
public interface TagValidator {
    Optional<String> validate(String value, Map<String, String> attributes);

    static TagValidator none() {
        return (value, attributes) -> Optional.empty();
    }

    default TagValidator and(TagValidator next) {
        return (value, attributes) -> {
            Optional<String> problem = validate(value, attributes);
            return problem.isPresent() ? problem : next.validate(value, attributes);
        };
    }
}

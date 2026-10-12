package com.craisinlord.talkbox.core.markup;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record TagSpec(
        String name,
        TagKind kind,
        ValueRule valueRule,
        Set<String> attributes,
        boolean anyAttributes,
        TagValidator validator,
        boolean substitution) {

    public TagSpec {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(valueRule, "valueRule");
        Objects.requireNonNull(validator, "validator");
        if (!TagLexer.isValidName(name) || !name.equals(name.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Tag names must be lowercase letters, digits, '_' or '-': '" + name + "'");
        }
        attributes = Set.copyOf(attributes);
        for (String attribute : attributes) {
            if (!TagLexer.isValidName(attribute) || !attribute.equals(attribute.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Invalid attribute name '" + attribute + "' on tag '" + name + "'");
            }
        }
        if (substitution && kind != TagKind.POINT) {
            throw new IllegalArgumentException("Substitution tag '" + name + "' must be a POINT tag");
        }
    }

    public static Builder range(String name) {
        return new Builder(name, TagKind.RANGE);
    }

    public static Builder point(String name) {
        return new Builder(name, TagKind.POINT);
    }

    public static Builder rangeOrPoint(String name) {
        return new Builder(name, TagKind.BOTH);
    }

    public boolean allowsAttribute(String attribute) {
        return anyAttributes || attributes.contains(attribute);
    }

    public Optional<String> check(String value, Map<String, String> givenAttributes) {
        if (valueRule == ValueRule.NONE && value != null) {
            return Optional.of("Tag [" + name + "] does not take a value");
        }
        if (valueRule == ValueRule.REQUIRED && value == null) {
            return Optional.of("Tag [" + name + "] needs a value, e.g. [" + name + "=...]");
        }
        for (String attribute : givenAttributes.keySet()) {
            if (!allowsAttribute(attribute)) {
                return Optional.of("Tag [" + name + "] has no attribute '" + attribute + "'");
            }
        }
        return validator.validate(value, givenAttributes);
    }

    public static final class Builder {
        private final String name;
        private final TagKind kind;
        private ValueRule valueRule = ValueRule.NONE;
        private Set<String> attributes = Set.of();
        private boolean anyAttributes;
        private TagValidator validator = TagValidator.none();
        private boolean substitution;

        private Builder(String name, TagKind kind) {
            this.name = name;
            this.kind = kind;
        }

        public Builder value(ValueRule rule) {
            this.valueRule = Objects.requireNonNull(rule, "rule");
            return this;
        }

        public Builder attributes(String... names) {
            this.attributes = Set.copyOf(Arrays.asList(names));
            return this;
        }

        public Builder anyAttributes() {
            this.anyAttributes = true;
            return this;
        }

        public Builder validator(TagValidator validator) {
            this.validator = Objects.requireNonNull(validator, "validator");
            return this;
        }

        public Builder substitution() {
            this.substitution = true;
            return this;
        }

        public TagSpec build() {
            return new TagSpec(name, kind, valueRule, attributes, anyAttributes, validator, substitution);
        }
    }
}

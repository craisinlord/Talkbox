package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.text.StyledText;

import java.util.List;
import java.util.Objects;

public record MarkupResult(StyledText text, List<MarkupDiagnostic> diagnostics) {
    public MarkupResult {
        Objects.requireNonNull(text, "text");
        diagnostics = List.copyOf(diagnostics);
    }

    public boolean hasErrors() {
        for (MarkupDiagnostic diagnostic : diagnostics) {
            if (diagnostic.isError()) {
                return true;
            }
        }
        return false;
    }

    public boolean isClean() {
        return diagnostics.isEmpty();
    }

    public List<MarkupDiagnostic> errors() {
        return diagnostics.stream().filter(MarkupDiagnostic::isError).toList();
    }

    public List<MarkupDiagnostic> warnings() {
        return diagnostics.stream().filter(diagnostic -> !diagnostic.isError()).toList();
    }
}

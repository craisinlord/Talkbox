package com.craisinlord.talkbox.core.bootstrap;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.load.lint.TextIssue;
import com.craisinlord.talkbox.core.load.lint.TextValidator;
import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.MarkupResult;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MarkupTextValidator implements TextValidator {
    public static final MarkupTextValidator STRICT = new MarkupTextValidator(MarkupParser.strict());

    private static final String CAMERA = "camera";

    private final MarkupParser parser;

    public MarkupTextValidator(MarkupParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser");
    }

    @Override
    public List<TextIssue> validate(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        MarkupResult result = parser.parse(text);
        List<TextIssue> issues = new ArrayList<>(result.diagnostics().size());
        for (MarkupDiagnostic diagnostic : result.diagnostics()) {
            issues.add(diagnostic.isError()
                    ? TextIssue.error(diagnostic.column(), diagnostic.message())
                    : TextIssue.warning(diagnostic.column(), diagnostic.message()));
        }
        for (StyledText.Event event : result.text().events()) {
            TbId camera = CAMERA.equals(event.tag()) && event.value() != null ? TbId.tryParse(event.value().trim(), TbId.DEFAULT_NAMESPACE) : null;
            String problem = camera == null ? null : CameraPresets.unknownProblem(camera);
            if (problem != null) {
                issues.add(TextIssue.warning(TextIssue.NO_COLUMN, problem + "; the default camera is used"));
            }
        }
        return issues;
    }
}

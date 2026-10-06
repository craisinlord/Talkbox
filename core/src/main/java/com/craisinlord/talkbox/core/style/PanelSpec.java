package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.style.ThemeDefinition.NineSlice;
import com.google.gson.JsonObject;

interface PanelSpec {
    Insets slices();

    Panel resolve(PanelScope scope, ContentProblems problems) throws ContentException;

    static PanelSpec of(Panel panel) {
        return panel instanceof NineSlice slice ? Sliced.of(slice) : new Fixed(panel);
    }

    record Fixed(Panel panel) implements PanelSpec {
        @Override
        public Insets slices() {
            return panel.slices();
        }

        @Override
        public Panel resolve(PanelScope scope, ContentProblems problems) {
            return panel;
        }
    }

    record Sliced(TextureRef texture, Insets slices, int width, int height) implements PanelSpec {
        static Sliced of(NineSlice slice) {
            return new Sliced(TextureRef.of(slice.texture()), slice.slices(), slice.textureWidth(), slice.textureHeight());
        }

        @Override
        public Panel resolve(PanelScope scope, ContentProblems problems) throws ContentException {
            return new NineSlice(scope.texture(texture), slices, width, height);
        }
    }

    record Layered(JsonObject json, Insets slices, ParseContext ctx) implements PanelSpec {
        @Override
        public Panel resolve(PanelScope scope, ContentProblems problems) throws ContentException {
            return LayeredPanelParser.parse(json, new ParseContext(ctx.file(), ctx.location(), problems), slices, scope);
        }
    }
}

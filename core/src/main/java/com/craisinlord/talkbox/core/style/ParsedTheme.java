package com.craisinlord.talkbox.core.style;

record ParsedTheme(ThemeDefinition definition, TextureNames textures, PanelSpec box, PanelSpec namePlate, PanelSpec indicator,
        PanelSpec decoration, boolean isAbstract) {
    static ParsedTheme of(ThemeDefinition definition) {
        return new ParsedTheme(definition, TextureNames.EMPTY, PanelSpec.of(definition.box()), PanelSpec.of(definition.namePlate()),
                PanelSpec.of(definition.continueIndicator().picture()), PanelSpec.of(definition.decoration().picture()), false);
    }
}

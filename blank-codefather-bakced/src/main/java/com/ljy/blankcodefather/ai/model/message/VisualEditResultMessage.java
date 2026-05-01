package com.ljy.blankcodefather.ai.model.message;

import com.ljy.blankcodefather.model.dto.app.visual.VisualEditResult;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class VisualEditResultMessage  {

    private String text;
    private VisualEditResult meta;

    public VisualEditResultMessage(String text, VisualEditResult meta) {

        this.text = text;
        this.meta = meta;
    }
}

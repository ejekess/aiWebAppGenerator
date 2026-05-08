package com.ljy.blankcodefather.model.dto.conversation;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ReplayTurn {

    private String role;

    private List<ReplayPart> parts = new ArrayList<>();
}

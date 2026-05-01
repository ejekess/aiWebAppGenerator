package com.ljy.blankcodefather.ai.model.parse;

public interface CodeParser<T> {
    T parseCode(String codeContent);
}
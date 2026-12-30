package com.joutio.screen.view;

/** Les questions que le lecteur a proposées à ce sujet, selon leur sort. */
public record OwnQuestionsItem(long pending, long approved, long rejected) {}

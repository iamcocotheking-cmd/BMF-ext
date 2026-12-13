package com.flashbackanimator.core;

/** A sampled transform ready to be applied by the renderer. */
public record PartOverride(Transform transform, BlendMode blendMode) {}

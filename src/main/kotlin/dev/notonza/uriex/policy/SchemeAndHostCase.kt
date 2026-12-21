package dev.notonza.uriex.policy

/** Maintain literal ASCII scheme and host spelling, independently of normalization. */
public enum class SchemeAndHostCase {
    Preserve,
    LowerCase,
}

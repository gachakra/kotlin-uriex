package dev.notonza.uriex.policy

/** Construction behavior for a nonempty rootless path combined with a host. */
public enum class WhenRelativePathWithHost {
    Throw,
    ToAbsolutePreservingDots,
    ToAbsoluteRemovingDots,
}

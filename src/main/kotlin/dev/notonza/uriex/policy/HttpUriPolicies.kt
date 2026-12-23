package dev.notonza.uriex.policy

/** Complete immutable settings. Use copy to change selected policy types. */
public data class HttpUriPolicies(
    public val whenRelativePathWithHost: WhenRelativePathWithHost = WhenRelativePathWithHost.ToAbsolutePreservingDots,
    public val schemeAndHostCase:        SchemeAndHostCase        = SchemeAndHostCase.Preserve,
    public val repeatedPathSlashes:      RepeatedPathSlashes      = RepeatedPathSlashes.Preserve,
)

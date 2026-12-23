package dev.notonza.uriex.component

/** Individual raw component roles, in canonical declaration order. */
public enum class HttpUriComponent {
    Scheme,
    UserInfo,
    Host,
    /** The raw port field, not its numeric or effective value. */
    Port,
    Path,
    Query,
    Fragment,
}

package dev.notonza.uriex.composition

import dev.notonza.uriex.component.HttpUriComponent
import dev.notonza.uriex.component.HttpUriComponent as C

/**
 * Names the supported projections of an HTTP URI. Each entry selects raw component roles.
 * [Origin] includes the scheme, host and raw port, while [Authority] includes
 * user information, host and raw port. The enclosing URI checks whether the projection is valid.
 *
 * Underscores separate components or component groups.
 * For example, [Path_Query] combines Path and Query,
 * while [WithoutQuery] expresses a single concept.
 */
@Suppress("EnumEntryName") // IntelliJ does it too.
public enum class HttpUriComposition(vararg selected: HttpUriComponent) {
    Full                 (*C.entries.toTypedArray()),
    Origin               (C.Scheme, C.Host, C.Port),
    Origin_Path          (C.Scheme, C.Host, C.Port, C.Path),
    Origin_Path_Query    (C.Scheme, C.Host, C.Port, C.Path, C.Query),
    Authority            (C.UserInfo, C.Host, C.Port),
    Authority_Path       (C.UserInfo, C.Host, C.Port, C.Path),
    Authority_Path_Query (C.UserInfo, C.Host, C.Port, C.Path, C.Query),
    Host_Port            (C.Host, C.Port),
    Host_Port_Path       (C.Host, C.Port, C.Path),
    Host_Port_Path_Query (C.Host, C.Port, C.Path, C.Query),
    Path                 (C.Path),
    Path_Query           (C.Path, C.Query),
    Path_Fragment        (C.Path, C.Fragment),
    Path_Query_Fragment  (C.Path, C.Query, C.Fragment),
    WithoutQuery         (C.Scheme, C.UserInfo, C.Host, C.Port, C.Path, C.Fragment),
    WithoutFragment      (C.Scheme, C.UserInfo, C.Host, C.Port, C.Path, C.Query);

    /** Stores membership once per entry. The public getter keeps this set private. */
    private val selection = selected.toSet()

    /** Returns a snapshot so mutating a Java view cannot change future projections. */
    public val components: Set<HttpUriComponent> get() = selection.toSet()
}

package dev.notonza.uriex.composition

import dev.notonza.uriex.component.HttpUriComponent
import dev.notonza.uriex.component.HttpUriComponent as C

/** Closed vocabulary of named structural projections (not arbitrary selections). */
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

    private val selection = selected.toSet()

    /** A snapshot; modifying a Java view cannot change this composition. */
    public val components: Set<HttpUriComponent> get() = selection.toSet()
}

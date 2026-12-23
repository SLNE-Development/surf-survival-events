package dev.slne.surf.survival.events.spleef.utils

import dev.slne.surf.api.paper.permission.PermissionRegistry

object PermissionList : PermissionRegistry() {
    private const val PREFIX = "surf.survival.events.spleef"
    private const val COMMAND_PREFIX = "$PREFIX.command"

    val COMMAND_COMMUNITY_MANAGER = create("$COMMAND_PREFIX.community_manager")
}

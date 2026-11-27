package com.dailyflow.app.navigation

object Routes {
    const val ARG_ROUTINE_ID = "routineId"
    const val ARG_LIMIT_ID = "limitId"
    const val ARG_TASK_ID = "taskId"
    /** Sentinel meaning "create a new item". */
    const val NEW_ID = -1L

    const val ROUTINE_EDIT = "routine_edit?$ARG_ROUTINE_ID={$ARG_ROUTINE_ID}"
    const val ONBOARDING = "onboarding"
    const val TASKS = "tasks"
    const val TASK_EDIT = "task_edit?$ARG_TASK_ID={$ARG_TASK_ID}"
    const val APP_LIMIT_EDIT = "app_limit_edit?$ARG_LIMIT_ID={$ARG_LIMIT_ID}"

    fun routineEdit(id: Long = NEW_ID) = "routine_edit?$ARG_ROUTINE_ID=$id"
    fun taskEdit(id: Long = NEW_ID) = "task_edit?$ARG_TASK_ID=$id"
    fun appLimitEdit(id: Long = NEW_ID) = "app_limit_edit?$ARG_LIMIT_ID=$id"
}

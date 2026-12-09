package com.energyeffect.ui.navigation

object Routes {
    const val AUTH = "auth"
    const val MENU = "menu"
    const val QUIZ_SETUP = "quiz_setup"
    const val QUIZ = "quiz"
    const val REVIEW = "review"
    const val SIMULATOR = "simulator"

    const val SIMULATOR_ROOM = "simulator/{roomCode}"

    fun simulatorRoom(roomCode: String): String = "simulator/$roomCode"
    const val PROFILE = "profile"
    const val REFERENCE = "reference"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
    const val HELP = "help"

    val bottomBar = setOf(MENU, QUIZ_SETUP, REFERENCE, SEARCH, PROFILE)

    fun title(route: String?): String = when (route) {
        MENU -> "ЭнергоЭффект"
        QUIZ_SETUP -> "Викторина"
        QUIZ -> "Викторина"
        REVIEW -> "Повторение ошибок"
        SIMULATOR -> "Аудит комнаты"
        PROFILE -> "Профиль"
        REFERENCE -> "Справочник"
        SEARCH -> "Поиск"
        NOTIFICATIONS -> "Уведомления"
        ADMIN -> "Преподаватель"
        HELP -> "Помощь"
        else -> "ЭнергоЭффект"
    }
}

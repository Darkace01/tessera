package dev.tessera.launcher.data

enum class TourMove { Tap, Hold, HoldCorner, Up, DownLeft, DownRight, Right, Left }

enum class TourStep(val title: String, val text: String, val move: TourMove) {
    Drawer("Open a drawer", "Your apps are sorted into drawers. Tap a drawer to open or close it.", TourMove.Tap),
    App("Change an app", "Touch and hold any app for its options, or drag it somewhere else. Open a drawer and try it.", TourMove.Hold),
    Up("Swipe up", "Swipe up from the dock.", TourMove.Up),
    PullLeft("Swipe down on the left", "Start on the left half of the screen. If a drawer is open, the first swipe closes it.", TourMove.DownLeft),
    PullRight("Swipe down on the right", "Now do the same on the right half.", TourMove.DownRight),
    Menu("Hold the search button", "Tap it to search. Touch and hold it for settings, new drawers, games and focus.", TourMove.HoldCorner),
    Cards("See your cards", "Swipe right for weather, calendar, notes and more. Hold a card to move it.", TourMove.Right),
    Chats("See your chats", "Swipe left twice to reach your messages and notifications.", TourMove.Left),
}

fun tourSteps(settings: Settings, paged: Boolean): List<TourStep> = TourStep.entries.filter { step ->
    when (step) {
        TourStep.Up -> settings.swipeUp != SwipeUpAction.Nothing
        TourStep.PullLeft -> settings.pullDown(left = true) != SwipeDownAction.Nothing
        TourStep.PullRight -> settings.pullDown(left = false) != SwipeDownAction.Nothing
        TourStep.Cards, TourStep.Chats -> paged
        else -> true
    }
}

fun TourStep.outcome(settings: Settings): String? = when (this) {
    TourStep.Up -> when (settings.swipeUp) {
        SwipeUpAction.Apps -> "It opens every app from A to Z."
        SwipeUpAction.Search -> "It opens search."
        SwipeUpAction.Notifications -> "It opens your notifications."
        SwipeUpAction.Nothing -> null
    }
    TourStep.PullLeft, TourStep.PullRight -> when (settings.pullDown(this == TourStep.PullLeft)) {
        SwipeDownAction.Search -> "It opens search."
        SwipeDownAction.Notifications -> "It opens your notifications."
        SwipeDownAction.Nothing -> null
    }
    else -> null
}

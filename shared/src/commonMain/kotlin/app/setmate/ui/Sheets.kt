package app.setmate.ui

import androidx.compose.runtime.Composable
import app.setmate.AppModel
import app.setmate.Sheet

/** The content of the open sheet. */
@Composable
fun SheetContent(model: AppModel, sheet: Sheet, close: () -> Unit) {
    when (sheet) {
        Sheet.NewPost -> NewPostSheet(model, close)
        is Sheet.SendWorkout -> SendWorkoutSheet(model, sheet.post, close)
        is Sheet.DeletePost -> DeletePostSheet(model, sheet.id, close)
        is Sheet.DeleteWorkout -> DeleteWorkoutSheet(model, sheet.id, close)
        is Sheet.Progress -> ProgressSheet(model, sheet.key, close)
        is Sheet.Guide -> GuideSheet(model, sheet.name, close)
        is Sheet.CheckIn -> CheckInSheet(model, sheet.day, close)
        is Sheet.ViewCheckIn -> ViewCheckInSheet(model, sheet.day, close)
        is Sheet.ReplyTo -> ReplySheet(model, sheet.item, close)
        is Sheet.RemoveBuddy -> RemoveBuddySheet(model, sheet.person, close)
        Sheet.NewRecord -> NewRecordSheet(model, close)
        is Sheet.AddFood -> AddFoodSheet(model, sheet.meal, close)
        Sheet.ChangeEmail -> ChangeEmailSheet(model, close)
        Sheet.ChangePassword -> ChangePasswordSheet(model, close)
        Sheet.Support -> SupportSheet(model, close)
        Sheet.Terms -> TermsSheet(close)
        Sheet.DeleteAccount -> DeleteAccountSheet(model, close)
    }
}

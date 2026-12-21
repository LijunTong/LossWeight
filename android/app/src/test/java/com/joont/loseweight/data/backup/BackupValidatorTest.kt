package com.joont.loseweight.data.backup

import com.joont.loseweight.data.AppPreferences
import com.joont.loseweight.data.local.ExerciseEntryEntity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupValidatorTest {
    private val validTime = 1_735_689_600_000L

    @Test
    fun allSevenReminderKindsAreAccepted() {
        val settings = AppPreferences(
            breakfastEnabled = true,
            lunchEnabled = true,
            dinnerEnabled = true,
            weightEnabled = true,
            waterEnabled = true,
            waistEnabled = true,
            weeklyReviewEnabled = true,
        )
        assertNull(BackupValidator.validate(BackupPayload(settings = settings)))
    }

    @Test
    fun enabledRemindersMustStayInsideTheAllowedWindow() {
        assertNotNull(
            BackupValidator.validate(BackupPayload(settings = AppPreferences(waistEnabled = true, waistMinutes = 22 * 60))),
        )
        assertNotNull(
            BackupValidator.validate(BackupPayload(settings = AppPreferences(waistEnabled = true, waistMinutes = 7 * 60 + 59))),
        )
        assertNull(
            BackupValidator.validate(BackupPayload(settings = AppPreferences(waistEnabled = true, waistMinutes = 21 * 60 + 59))),
        )
    }

    @Test
    fun diagnosticRetentionMustBeSevenThirtyOrNinetyDays() {
        assertNull(BackupValidator.validate(BackupPayload(settings = AppPreferences(diagnosticLogRetentionDays = 7))))
        assertNull(BackupValidator.validate(BackupPayload(settings = AppPreferences(diagnosticLogRetentionDays = 90))))
        assertNotNull(BackupValidator.validate(BackupPayload(settings = AppPreferences(diagnosticLogRetentionDays = 14))))
    }

    @Test
    fun manualExerciseWithoutWeightSnapshotIsAccepted() {
        val entry = ExerciseEntryEntity(
            id = "e1", loggedEpochDay = 20_000L, exerciseTypeId = "strength", nameSnapshot = "力量训练",
            durationMin = 30, intensity = "MODERATE", met = 0.0, weightSnapshotKg = 0.0, kcalEstimated = 120,
            isStrength = true, note = null, loggedAtMillis = validTime, createdAtMillis = validTime, updatedAtMillis = validTime,
        )
        assertNull(BackupValidator.validate(BackupPayload(exerciseEntries = listOf(entry))))
        assertNotNull(
            BackupValidator.validate(
                BackupPayload(exerciseEntries = listOf(entry.copy(id = "e2", weightSnapshotKg = 5.0))),
            ),
        )
    }
}

package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "usup_ai_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val GUEST_MODE = booleanPreferencesKey("guest_mode_active")
        val ONBOARDED = booleanPreferencesKey("has_completed_welcome")
        val QUICK_NAME = stringPreferencesKey("quick_student_name")
        val QUICK_GRADE = stringPreferencesKey("quick_student_grade")
    }

    val themePreference: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        ThemePreference.fromName(prefs[Keys.THEME])
    }

    val isGuestMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.GUEST_MODE] ?: false
    }

    val hasCompletedWelcome: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ONBOARDED] ?: false
    }

    val quickStudentName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.QUICK_NAME] ?: "Student"
    }

    val quickStudentGrade: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.QUICK_GRADE] ?: "Class 10"
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME] = preference.name
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GUEST_MODE] = enabled
            if (enabled) {
                prefs[Keys.ONBOARDED] = true
            }
        }
    }

    suspend fun enterPasswordlessQuickLogin(name: String, gradeLevel: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_NAME] = name.trim().ifBlank { "Student" }.take(60)
            prefs[Keys.QUICK_GRADE] = gradeLevel.trim().ifBlank { "Class 10" }.take(40)
            prefs[Keys.GUEST_MODE] = true
            prefs[Keys.ONBOARDED] = true
        }
    }

    suspend fun setHasCompletedWelcome(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDED] = completed
        }
    }
}

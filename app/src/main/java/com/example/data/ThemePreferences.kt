package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    LIGHT, DARK, AUTO
}

class ThemePreferences(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: ThemePreferences? = null

        /**
         * Process-wide instance. Every screen and ViewModel must share one instance,
         * otherwise their StateFlows diverge (e.g. an avatar restored from the cloud
         * by the ViewModel would not show up in the UI until the app restarts).
         */
        fun getInstance(context: Context): ThemePreferences =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: ThemePreferences(context.applicationContext).also { INSTANCE = it }
            }
    }

    private val prefs = context.applicationContext.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.AUTO.name) ?: ThemeMode.AUTO.name)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _selectedAvatarIndex = MutableStateFlow(
        prefs.getInt("selected_avatar_index", 1)
    )
    val selectedAvatarIndex: StateFlow<Int> = _selectedAvatarIndex.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit {
            putString("theme_mode", mode.name)
        }
        _themeMode.value = mode
    }

    fun setAvatarIndex(index: Int) {
        prefs.edit {
            putInt("selected_avatar_index", index)
        }
        _selectedAvatarIndex.value = index
    }

    // Layered avatar (encoded AvatarConfig). Empty = not customized yet: show the legacy picture.
    private val _avatarConfig = MutableStateFlow(
        prefs.getString("avatar_config", "") ?: ""
    )
    val avatarConfig: StateFlow<String> = _avatarConfig.asStateFlow()

    fun setAvatarConfig(encoded: String) {
        prefs.edit {
            putString("avatar_config", encoded)
        }
        _avatarConfig.value = encoded
    }

    // Onboarding
    private val _isOnboardingComplete = MutableStateFlow(
        prefs.getBoolean("onboarding_complete", false)
    )
    val isOnboardingComplete: StateFlow<Boolean> = _isOnboardingComplete.asStateFlow()

    fun setOnboardingComplete(complete: Boolean) {
        prefs.edit {
            putBoolean("onboarding_complete", complete)
        }
        _isOnboardingComplete.value = complete
    }

    // True while the app is used without an account.
    private val _isGuest = MutableStateFlow(prefs.getBoolean("is_guest", false))
    val isGuest: StateFlow<Boolean> = _isGuest.asStateFlow()

    fun setGuest(guest: Boolean) {
        prefs.edit { putBoolean("is_guest", guest) }
        _isGuest.value = guest
    }

    // The name chosen in the onboarding. Empty = use the account's name.
    private val _displayName = MutableStateFlow(prefs.getString("display_name", "") ?: "")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    fun setDisplayName(name: String) {
        prefs.edit { putString("display_name", name) }
        _displayName.value = name
    }

    // Other people only see this user after they chose to join.
    private val _isOnLeaderboard = MutableStateFlow(prefs.getBoolean("on_leaderboard", false))
    val isOnLeaderboard: StateFlow<Boolean> = _isOnLeaderboard.asStateFlow()

    fun setOnLeaderboard(joined: Boolean) {
        prefs.edit { putBoolean("on_leaderboard", joined) }
        _isOnLeaderboard.value = joined
    }

    private val _gender = MutableStateFlow(
        prefs.getString("user_gender", "") ?: ""
    )
    val gender: StateFlow<String> = _gender.asStateFlow()

    fun setGender(gender: String) {
        prefs.edit {
            putString("user_gender", gender)
        }
        _gender.value = gender
    }

    private val _profession = MutableStateFlow(
        prefs.getString("user_profession", "") ?: ""
    )
    val profession: StateFlow<String> = _profession.asStateFlow()

    fun setProfession(profession: String) {
        prefs.edit {
            putString("user_profession", profession)
        }
        _profession.value = profession
    }

    private val _isSoundEnabled = MutableStateFlow(
        prefs.getBoolean("sound_effects_enabled", true)
    )
    val isSoundEnabled: StateFlow<Boolean> = _isSoundEnabled.asStateFlow()

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit {
            putBoolean("sound_effects_enabled", enabled)
        }
        _isSoundEnabled.value = enabled
    }

    private val _isCelebrationEnabled = MutableStateFlow(
        prefs.getBoolean("fox_celebrations_enabled", true)
    )
    val isCelebrationEnabled: StateFlow<Boolean> = _isCelebrationEnabled.asStateFlow()

    fun setCelebrationEnabled(enabled: Boolean) {
        prefs.edit {
            putBoolean("fox_celebrations_enabled", enabled)
        }
        _isCelebrationEnabled.value = enabled
    }

    // UID of the account that owns the habit data currently stored on this device,
    // or GuestData.OWNER for habits made before signing in.
    var localDataOwnerUid: String?
        get() = prefs.getString("local_data_owner_uid", null)
        set(value) = prefs.edit { putString("local_data_owner_uid", value) }
}

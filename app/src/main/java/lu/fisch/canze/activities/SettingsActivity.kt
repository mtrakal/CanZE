/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.ui.navigation.ScreenIntents

/**
 * The settings were a `PreferenceFragmentCompat` over SharedPreferences here. Since 4.6 they are
 * the Compose screen `ui.settings.SettingsScreen` over the DataStore settings
 * (`data.settings.DataStoreSettingsRepository`), which `Screens.byActivity` opens for this class.
 * This activity only forwards to it, should anything still start it directly; 5.1 deletes it.
 *
 * Moved: the setting keys to `domain.settings.SettingKeys`, the device types to
 * `domain.settings.DeviceTypes`, `convertOldSettings` to `data.settings.OldSettingsMigration`.
 */
class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(ScreenIntents.forActivity(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT))
        finish()
    }
}

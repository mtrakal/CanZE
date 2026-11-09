package lu.fisch.canze.activities

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.AdapterView.OnItemClickListener
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.fragments.CustomFragment

class SettingsCustomActivity : AppCompatActivity() {
    private var all: ListView? = null
    private var selected: ListView? = null
    private var allPos = -1
    private var selPos = -1
    private val registry = ActivityRegistry.instance

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val actionBar = supportActionBar
        if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true)

        setContentView(R.layout.activity_settings_custom)
        SystemUiCompat.applySafeSystemBars(this)
        // targetSdk 36 does not call onBackPressed (predictive back): save on the back gesture here
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    saveSettings()
                    MainActivity.getInstance().handleDarkMode()
                    finish()
                }
            },
        )

        all = findViewById<View?>(R.id.lstAll) as ListView
        all?.choiceMode = ListView.CHOICE_MODE_SINGLE
        val adapter: ArrayAdapter<*> = ArrayAdapter<String?>(
            applicationContext,
            R.layout.spinner_item,
            registry.getActivities(),
        )
        all?.adapter = adapter
        all?.isClickable = true
        all?.onItemClickListener = object : OnItemClickListener {
            override fun onItemClick(arg0: AdapterView<*>?, arg1: View?, position: Int, arg3: Long) {
                allPos = position
            }
        }

        loadSelected()

        selected = findViewById<View?>(R.id.lstSelected) as ListView
        selected?.choiceMode = ListView.CHOICE_MODE_SINGLE
        selected?.isClickable = true
        selected?.onItemClickListener = object : OnItemClickListener {
            override fun onItemClick(arg0: AdapterView<*>?, arg1: View?, position: Int, arg3: Long) {
                selPos = position
            }
        }

        // add Button
        findViewById<View>(R.id.btnAdd)?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (allPos != -1) {
                    registry.addToSelected(allPos)
                    loadSelected()
                }
            }
        })

        // remove Button
        findViewById<View>(R.id.btnRemove)?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (selPos != -1) {
                    registry.removeFromSelected(selPos)
                    loadSelected()
                }
            }
        })

        // up Button
        findViewById<View>(R.id.btnUp)?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (selPos != -1) {
                    if (registry.moveSelectedUp(selPos)) {
                        loadSelected()
                        selPos--
                        selected?.requestFocusFromTouch()
                        selected?.setItemChecked(selPos, true)
                        selected?.setSelection(selPos)
                    }
                }
            }
        })

        // down Button
        findViewById<View>(R.id.btnDown)?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (selPos != -1) {
                    if (registry.moveSelectedDown(selPos)) {
                        loadSelected()
                        selPos++
                        selected?.requestFocusFromTouch()
                        selected?.setItemChecked(selPos, true)
                        selected?.setSelection(selPos)
                    }
                }
            }
        })
    }

    private fun loadSelected() {
        selected = findViewById<View?>(R.id.lstSelected) as ListView
        val adapter: ArrayAdapter<*> = ArrayAdapter<String?>(
            applicationContext,
            R.layout.spinner_item,
            registry.getSelected(),
        )
        selected?.adapter = adapter
    }

    private fun saveSettings() {
        // removed the MainActivity.getInstance(), as we got a nullException, 20210104
        CanZeApplication.container.settingsRepository.edit {
            for (i in 0..<CustomFragment.BUTTONCOUNT) {
                if (i < registry.selectedSize()) {
                    this[SettingKeys.customButton(i)] = registry.getPos(registry.selectedGet(i))
                } else {
                    this[SettingKeys.customButton(i)] = -1
                }
            }
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.itemId

        if (id == android.R.id.home) {
            saveSettings()
            // MainActivity.getInstance().handleDarkMode();
            finish()
            return true
        } else if (id == R.id.action_cancel) {
            finish()
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        // Inflate the menu; this adds items to the action bar if it is present.
        menuInflater.inflate(R.menu.menu_settings, menu)
        return true
    }
}

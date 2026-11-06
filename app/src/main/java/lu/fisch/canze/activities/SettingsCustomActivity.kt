package lu.fisch.canze.activities

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.AdapterView.OnItemClickListener
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.R
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.fragments.CustomFragment

class SettingsCustomActivity : AppCompatActivity() {
    private var all: ListView? = null
    private var selected: ListView? = null
    private var allPos = -1
    private var selPos = -1
    private val registry = ActivityRegistry.instance

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val actionBar = getSupportActionBar()
        if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true)

        setContentView(R.layout.activity_settings_custom)
        SystemUiCompat.applySafeSystemBars(this)

        all = findViewById<View?>(R.id.lstAll) as ListView
        all?.setChoiceMode(ListView.CHOICE_MODE_SINGLE)
        val adapter: ArrayAdapter<*> = ArrayAdapter<String?>(
            getApplicationContext(),
            R.layout.spinner_item,
            registry.getActivities()
        )
        all?.setAdapter(adapter)
        all?.setClickable(true)
        all?.setOnItemClickListener(object : OnItemClickListener {
            override fun onItemClick(arg0: AdapterView<*>?, arg1: View?, position: Int, arg3: Long) {
                allPos = position
            }
        })

        loadSelected()

        selected = findViewById<View?>(R.id.lstSelected) as ListView
        selected?.setChoiceMode(ListView.CHOICE_MODE_SINGLE)
        selected?.setClickable(true)
        selected?.setOnItemClickListener(object : OnItemClickListener {
            override fun onItemClick(arg0: AdapterView<*>?, arg1: View?, position: Int, arg3: Long) {
                selPos = position
            }
        })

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
            getApplicationContext(),
            R.layout.spinner_item,
            registry.getSelected()
        )
        selected?.setAdapter(adapter)
    }

    private fun saveSettings() {
        // removed the MainActivity.getInstance(), as we got a nullException, 20210104
        val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        val editor = settings.edit()
        for (i in 0..<CustomFragment.BUTTONCOUNT) {
            if (i < registry.selectedSize()) editor.putInt("buttonC" + i, registry.getPos(registry.selectedGet(i)))
            else editor.putInt("buttonC" + i, -1)
        }
        editor.apply()
    }

    override fun onBackPressed() {
        // MainActivity.toast(MainActivity.TOAST_NONE, R.string.toast_PleaseUseTop);
        saveSettings()
        MainActivity.getInstance().handleDarkMode()
        super.onBackPressed()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.getItemId()

        if (id == android.R.id.home) {
            saveSettings()
            //MainActivity.getInstance().handleDarkMode();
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
        getMenuInflater().inflate(R.menu.menu_settings, menu)
        return true
    }
}

package lu.fisch.canze.activities

import android.os.Bundle
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.R

class CanSeeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getSupportActionBar()!!.setDisplayHomeAsUpEnabled(true)
        setContentView(R.layout.activity_can_see)
        SystemUiCompat.applySafeSystemBars(this)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.getItemId()

        if (id == android.R.id.home) {
            saveOptions()
            finish()
            return true
        } else if (id == R.id.action_cancel) {
            // finish without saving the settings
            finish()
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    override fun onBackPressed() {
        //toast(MainActivity.TOAST_NONE, R.string.toast_PleaseUseTop);
        saveOptions()
        super.onBackPressed()
    }

    private fun saveOptions() {
    }
}

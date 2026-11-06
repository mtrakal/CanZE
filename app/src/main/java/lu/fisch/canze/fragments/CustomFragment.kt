package lu.fisch.canze.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.Fragment
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.ActivityRegistry.Companion.instance
import lu.fisch.canze.ui.navigation.ScreenIntents

class CustomFragment : Fragment() {
    // own reference to the inflated layout (the Java field "view" hid Fragment.getView())
    private var rootView: View? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        // Inflate the layout for this fragment
        val view = inflater.inflate(R.layout.fragment_custom, container, false)
        this.rootView = view
        loadButtons()
        return view
    }

    override fun onResume() {
        super.onResume()
        loadButtons()
    }

    fun loadButtons() {
        val registry = instance
        val root = rootView ?: return

        for (i in 0..<BUTTONCOUNT) {
            val buttonId = resources.getIdentifier("buttonC" + i, "id", MainActivity.getInstance().applicationContext.packageName)
            val button = root.findViewById<Button>(buttonId) ?: continue
            val a = if (i < registry.selectedSize()) registry.selectedGet(i) else null
            if (a != null) {
                button.text = a.title

                // int drawableId = getResources().getIdentifier(a.getDrawable(), "id",MainActivity.getInstance().getApplicationContext().getPackageName());
                val icon = this.resources.getDrawable(a.drawable) // drawableId);
                button.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null)
                activateButton(root, buttonId, a.classOf)
                button.visibility = View.VISIBLE
            } else {
                button.visibility = View.INVISIBLE
            }
        }
    }

    private fun activateButton(view: View, buttonId: Int, activityClass: Class<*>?) {
        val button = view.findViewById<Button>(buttonId)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                if (!MainActivity.isSafe) return
                if (MainActivity.device == null) {
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), R.string.toast_AdjustSettings)
                    return
                }
                MainActivity.getInstance().leaveBluetoothOn = true
                val intent = ScreenIntents.forActivity(MainActivity.getInstance(), activityClass)
                this@CustomFragment.startActivityForResult(intent, MainActivity.LEAVE_BLUETOOTH_ON)
            }
        })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        MainActivity.getInstance().onActivityResult(requestCode, resultCode, data)
    }

    companion object {
        const val BUTTONCOUNT: Int = 14
    }
}

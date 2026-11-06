package lu.fisch.canze.adapters

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.TextView
import lu.fisch.canze.R
import lu.fisch.canze.classes.LoggingLogger.Companion.instance

/**
 * Created by robert.fisch on 16.03.17.
 */
class FieldAdapter(
    private val context: Context,
    private val layoutResourceId: Int, // the list will hold a reference to the entire data structure
    private val data: ArrayList<LoggerField>,
) : ArrayAdapter<Any?>(context, layoutResourceId, data) {
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        var row = convertView
        val holder: FieldHolder

        if (row == null) {
            // this will inflate the XML layout to the row
            val inflater = (context as Activity).layoutInflater
            row = inflater.inflate(layoutResourceId, parent, false)

            holder = FieldHolder()
            // get the references to the persons list information
            holder.field = row.findViewById<TextView>(R.id.sid)
            holder.interval = row.findViewById<TextView>(R.id.interval)
            holder.deleteButton = row.findViewById<Button>(R.id.deleteButton)

            row.tag = holder
        } else {
            holder = row.tag as FieldHolder
        }

        // get the person
        val loggerField = data.get(position)
        // fill the list items
        holder.field?.text = loggerField.field.toString()
        holder.interval?.text = loggerField.interval.toString() + " s"
        holder.deleteButton?.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                instance.remove(loggerField.field)
                data.removeAt(position)
                this@FieldAdapter.notifyDataSetChanged()
            }
        })

        return row
    }

    /**
     * a static data class to hold a persons information as show in the list
     */
    internal class FieldHolder {
        var field: TextView? = null
        var interval: TextView? = null
        var deleteButton: Button? = null
    }
}

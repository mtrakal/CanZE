package lu.fisch.canze.activities

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.adapters.FieldAdapter
import lu.fisch.canze.classes.LoggingLogger
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance

class LoggingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_logging)
        SystemUiCompat.applySafeSystemBars(this)

        MainActivity.debug("LoggingActivity: onCreate")

        // load logging logger
        LoggingLogger.instance
        updateList()

        val arrayFieldAdapter: ArrayAdapter<Field?>?
        val field = findViewById<Spinner>(R.id.field)
        arrayFieldAdapter = ArrayAdapter<Field?>(this, android.R.layout.simple_list_item_1)
        arrayFieldAdapter.add(Fields.instance.getBySID("5d7.0")) // speed
        arrayFieldAdapter.add(Fields.instance.getBySID("800.6109.24")) // power
        field.setAdapter(arrayFieldAdapter)

        val arrayStringAdapter: ArrayAdapter<String?>?
        val interval = findViewById<Spinner>(R.id.interval)
        arrayStringAdapter = ArrayAdapter<String?>(this, android.R.layout.simple_list_item_1)
        run {
            var i = 5
            while (i < 30) {
                arrayStringAdapter.add(i.toString() + " s")
                i += 5
            }
        }
        var i = 30
        while (i <= 120) {
            arrayStringAdapter.add(i.toString() + " s")
            i += 30
        }
        interval.setAdapter(arrayStringAdapter)

        val addButton = findViewById<Button>(R.id.addButton)
        addButton.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                val loggingLogger = LoggingLogger.instance

                var intervalString = interval.getSelectedItem().toString()
                intervalString = intervalString.replace(" s", "")
                val interval = intervalString.toInt()

                // add to logger
                val selectedField = field.getSelectedItem() as? lu.fisch.canze.actors.Field
                if (selectedField != null) loggingLogger.add(selectedField, interval)
                updateList()
            }
        })
    }


    private fun updateList() {
        val listView = findViewById<ListView>(R.id.selectedFieldsList)
        val fieldAdapter = FieldAdapter(MainActivity.getInstance(), R.layout.logger_field, LoggingLogger.instance.loggingFields)
        listView.setAdapter(fieldAdapter)

        /*
        ArrayAdapter arrayAdapter = new ArrayAdapter<>(this,android.R.layout.simple_list_item_1);

        LoggingLogger loggingLogger = LoggingLogger.getInstance();
        MainActivity.debug("Logger: actual fields in list = "+loggingLogger.size());
        for(int i=0; i<loggingLogger.size(); i++) {
            arrayAdapter.add(loggingLogger.getField(i)+"\n"+loggingLogger.getIntnerval(i)+" s");
        }
        listView.setAdapter(arrayAdapter);
        */
    }
}

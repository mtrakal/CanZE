package lu.fisch.canze.activities

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import android.widget.TextView
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class RangeActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var distance = 0.0
    private var range = 0.0
    private var rangeWorst = 0.0
    private var rangeBest = 0.0
    private var energy = 0.0
    private var consumption = 1.0
    private var consumptionWorst = 1.0
    private var consumptionBest = 1.0

    private var loss = 0.1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_range)

        val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        loss = settings.getInt("loss", 10) / 100.0
        MainActivity.debug("LOSS (load): " + loss)

        val seekBar = findViewById<SeekBar>(R.id.seekBar)
        seekBar.progress = (loss * 100).toInt() + 50
        // ((TextView) findViewById(R.id.lossView)).setText(seekBar.getProgress()+"%");
        // ((TextView) findViewById(R.id.lossView)).setText(String.format(Locale.getDefault(), "%d%%", seekBar.getProgress()));
        updateSeekBar(seekBar)

        seekBar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                updateSeekBar(seekBar)

                // save value
                val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
                val editor = settings.edit()
                editor.putInt("loss", (loss * 100).toInt())
                editor.apply()
                MainActivity.debug("LOSS (save): " + loss)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                updateSeekBar(seekBar)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                updateSeekBar(seekBar)
            }
        })
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.RangeEstimate, 2000)
        addField(Sid.AvailableEnergy, 2000)
        addField(Sid.AverageConsumption, 2000)
        addField(Sid.WorstAverageConsumption, 8000)
        addField(Sid.BestAverageConsumption, 8000)
    }

    private fun updateSeekBar(seekBar: SeekBar) {
        val progressPosition = seekBar.progress
        loss = (progressPosition - 50) / 100.0
        (findViewById<View?>(R.id.lossView) as TextView).text = String.format(Locale.getDefault(), "%d%%", progressPosition - 50)
        updateRange()
    }

    private fun updateRange() {
        val tv: TextView?
        tv = findViewById<TextView?>(R.id.canzeRange)
        if (tv != null) tv.text = String.format(Locale.getDefault(), "%.1f - %.1f - %.1f", rangeWorst, range * (1 - loss), rangeBest)
        /*
        ((TextView) findViewById(R.id.canzeRange)).setText(
                (Math.floor(rangeWorst*100))/100. +" > "+
                (Math.floor(range*100*(1-loss)))/100.+" > "+
                (Math.floor(rangeBest*100))/100.
        ); */
    }

    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                // ProgressBar pb;
                val tv: TextView?

                when (fieldId) {
                    Sid.RangeEstimate -> {
                        distance = field.getValue()
                        tv = findViewById<TextView?>(R.id.carRange)
                        if (tv != null) tv.text = String.format(Locale.getDefault(), "%.1f", distance)
                    }

                    Sid.AvailableEnergy -> {
                        energy = field.getValue()
                        range = energy / consumption * 100
                        rangeWorst = energy / consumptionWorst * 100
                        rangeBest = energy / consumptionBest * 100
                        updateRange()
                    }

                    Sid.AverageConsumption -> {
                        consumption = field.getValue()
                        range = energy / consumption * 100
                        updateRange()
                    }

                    Sid.WorstAverageConsumption -> {
                        consumptionWorst = field.getValue()
                        rangeWorst = energy / consumptionWorst * 100
                        updateRange()
                    }

                    Sid.BestAverageConsumption -> {
                        consumptionBest = field.getValue()
                        rangeBest = energy / consumptionBest * 100
                        updateRange()
                    }
                }
            }
        })
    }
}

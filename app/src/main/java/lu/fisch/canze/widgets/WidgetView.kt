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
package lu.fisch.canze.widgets

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.Point
import android.os.Handler
import android.os.Message
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.View.OnTouchListener
import android.view.WindowManager
import java.lang.reflect.Constructor
import java.util.Locale
import kotlin.math.abs
import lu.fisch.awt.Color.Companion.decode
import lu.fisch.awt.Graphics
import lu.fisch.canze.R
import lu.fisch.canze.activities.CanzeActivity
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.WidgetActivity
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.Intervals
import lu.fisch.canze.classes.Options
import lu.fisch.canze.interfaces.DrawSurfaceInterface

class WidgetView : SurfaceView, DrawSurfaceInterface, SurfaceHolder.Callback, OnTouchListener {
    // a reference to the drawing thread
    private var drawThread: DrawThread? = null

    // your application certainly needs some data model
    private var drawable: Drawable? = null

    /* *************************************
     * Getter & Setter
     * *************************************/
    @JvmField
    var fieldSID: String? = ""

    private var clickable = true

    protected var landscape: Boolean = true

    private var canzeActivity: CanzeActivity? = null


    fun setDrawable(drawable: Drawable) {
        this.drawable = drawable
        //if(drawable.getDrawSurface()==null)
        drawable.drawSurface = this
        repaint()
    }

    fun getDrawable(): Drawable? {
        return drawable
    }

    constructor(context: Context) : super(context) {
        init(context, null)
        setOnTouchListener(this)
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init(context, attrs)
        setOnTouchListener(this)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        init(context, attrs)
        setOnTouchListener(this)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)

        landscape = (right - left) > (bottom - top)
        if (changed) drawable?.onLayout(landscape)
    }

    fun reset() {
        drawable?.reset()
        repaint()
    }

    fun extractCarValue(values: Array<String?>): String? {
        // the first value is the default one
        var carValue = values[0]

        for (i in 1..<values.size) if (values[i]!!.startsWith(MainActivity.car.toString() + ":")) carValue = values[i]!!.split(":".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()[1]

        return carValue
    }

    fun init(context: Context, attrs: AttributeSet?) {
        // register our interest in hearing about changes to our surface
        val holder = getHolder()
        holder.addCallback(this)
        // make sure we get key events
        setFocusable(true)

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = wm.defaultDisplay
        val size = Point()
        display.getSize(size)

        // read attributes
        if (attrs != null) {
            try {
                // create configured widget
                val widgets = arrayOf<String>("Tacho", "Kompass", "Bar", "BatteryBar", "Plotter", "Label", "Timeplot", "BarGraph")
                val attributes = context.theme.obtainStyledAttributes(attrs, R.styleable.WidgetView, 0, 0)
                val widgetIndex = attributes.getInt(R.styleable.WidgetView_widget, 0)
                if (widgetIndex < widgets.size) {
                    val widget = widgets[widgetIndex]
                    //MainActivity.debug("WidgetView: I am a "+widget);
                    val clazz = Class.forName("lu.fisch.canze.widgets." + widget)
                    //Constructor<?> constructor = clazz.getConstructor(null);
                    val constructor: Constructor<*> = clazz.getConstructor()
                    val d = constructor.newInstance() as Drawable
                    drawable = d
                    d.drawSurface = this@WidgetView
                    // apply attributes
                    d.min = extractCarValue(attributes.getString(R.styleable.WidgetView_axisMinY)!!.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray())!!.toInt()
                    d.max = extractCarValue(attributes.getString(R.styleable.WidgetView_axisMaxY)!!.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray())!!.toInt()
                    //drawable.setMin(attributes.getInt(R.styleable.WidgetView_min, 0));
                    //drawable.setMax(attributes.getInt(R.styleable.WidgetView_max, 0));
                    d.majorTicks = extractCarValue(attributes.getString(R.styleable.WidgetView_majorTicks)!!.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray())!!.toInt()
                    d.minorTicks = extractCarValue(attributes.getString(R.styleable.WidgetView_minorTicks)!!.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray())!!.toInt()
                    //drawable.setMajorTicks(attributes.getInt(R.styleable.WidgetView_majorTicks, 0));
                    //drawable.setMinorTicks(attributes.getInt(R.styleable.WidgetView_minorTicks, 0));
                    d.title = attributes.getString(R.styleable.WidgetView_text) ?: ""
                    d.isShowLabels = attributes.getBoolean(R.styleable.WidgetView_showLabels, true)
                    d.isShowValue = attributes.getBoolean(R.styleable.WidgetView_showValue, true)
                    d.isInverted = attributes.getBoolean(R.styleable.WidgetView_isInverted, false)

                    val colorRangesJson = attributes.getString(R.styleable.WidgetView_colorRanges)
                    if (colorRangesJson != null && !colorRangesJson.trim { it <= ' ' }.isEmpty()) d.colorRanges = ColorRanges(colorRangesJson.replace("'", "\""))

                    val foreground = attributes.getString(R.styleable.WidgetView_foregroundColor)
                    if (foreground != null && !foreground.isEmpty()) d.foreground = decode(foreground)

                    val background = attributes.getString(R.styleable.WidgetView_backgroundColor)
                    if (background != null && !background.isEmpty()) d.background = decode(background)

                    val intermediate = attributes.getString(R.styleable.WidgetView_intermediateColor)
                    if (intermediate != null && !intermediate.isEmpty()) d.intermediate = decode(intermediate)

                    val titleColor = attributes.getString(R.styleable.WidgetView_titleColor)
                    if (titleColor != null && !titleColor.isEmpty()) d.titleColor = decode(titleColor)

                    val intervalJson = attributes.getString(R.styleable.WidgetView_intervals)
                    if (intervalJson != null && !intervalJson.trim { it <= ' ' }.isEmpty()) d.intervals = Intervals(intervalJson.replace("'", "\""))

                    val optionsJson = attributes.getString(R.styleable.WidgetView_options)
                    if (optionsJson != null && !optionsJson.trim { it <= ' ' }.isEmpty()) d.options = Options(optionsJson.replace("'", "\""))

                    //drawable.setMinAlt(attributes.getInt(R.styleable.WidgetView_minAlt, -1));
                    //drawable.setMaxAlt(attributes.getInt(R.styleable.WidgetView_maxAlt, -1));
                    val minAlt = attributes.getString(R.styleable.WidgetView_axisMinYAlt)
                    if (minAlt != null && !minAlt.trim { it <= ' ' }.isEmpty()) d.minAlt = (extractCarValue(minAlt.split(",".toRegex()).dropLastWhile { it.isEmpty() }
                        .toTypedArray())!!.toInt())

                    val maxAlt = attributes.getString(R.styleable.WidgetView_axisMaxYAlt)
                    if (maxAlt != null && !maxAlt.trim { it <= ' ' }.isEmpty()) d.maxAlt = (extractCarValue(maxAlt.split(",".toRegex()).dropLastWhile { it.isEmpty() }
                        .toTypedArray())!!.toInt())

                    d.timeScale = attributes.getInt(R.styleable.WidgetView_timeScale, 1)

                    fieldSID = attributes.getString(R.styleable.WidgetView_fieldSID)
                    if (fieldSID != null && fieldSID != "") {
                        val sids: Array<String?> = fieldSID!!.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                        for (s in sids.indices) {
                            val field = MainActivity.fields.getBySID(sids[s]!!)
                            if (field == null) {
                                //MainActivity.debug("WidgetView: init: Field with SID <" + sids[s] + "> (index <" + s + "> in <" + R.styleable.WidgetView_text + "> not found!");
                                MainActivity.toast(MainActivity.TOAST_NONE.toInt(), String.format(Locale.getDefault(), MainActivity.getStringSingle(R.string.format_NoSid), "Widget", sids[s]))
                            } else if (field.responseId == "999999") {
                                //do nothing for temporary disabled fields
                            } else {
                                // add field to list of registered sids for this widget
                                d.addField(field.sID)
                                // add listener
                                field.addListener(d)
                                // add filter to reader
                                val interval = d.intervals!!.getInterval(field.sID)
                                if (interval == -1) MainActivity.device?.addActivityField(field, 0) // JM added 0, see that method for rationale
                                else MainActivity.device?.addActivityField(field, interval)
                            }
                        }
                    }

                    //MainActivity.debug("WidgetView: My SID is "+fieldSID);
                    if (MainActivity.milesMode) d.title = d.title.replace("km", "mi")
                } else {
                    MainActivity.debug("WidgetView: init: WidgetIndex " + widgetIndex + " is wrong!? Not registered in <WidgetView>?")
                }
            } catch (e: Exception) {
                Crashlytics.logException(e)
            }
        }

        // in case your application needs one or more timers,
        // you have to put them here
        /*Timer timer = new Timer();
        timer.schedule(new TimerTask() {
			@Override
			public void run() {
				repaint();
			}
		}, 100, 100);
		*/
    }

    private var motionDown = false
    private var motionMove = false
    private var downX = 0f
    private var downY = 0f

    override fun onTouch(v: View?, event: MotionEvent): Boolean {
        // react on touch events
        // get pointer index from the event object
        val pointerIndex = event.actionIndex

        // get pointer ID
        val pointerId = event.getPointerId(pointerIndex)

        // get masked (not specific to a pointer) action
        val maskedAction = event.actionMasked

        MainActivity.debug("WidgetView: maskedAction = " + maskedAction)

        when (maskedAction) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                motionDown = true
                downX = event.x
                downY = event.y
            }

            MotionEvent.ACTION_MOVE -> {
                if (abs(downX - event.x) + abs(downY - event.y) > 20) {
                    motionMove = true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (!motionMove && clickable && MainActivity.isSafe) {
                    canzeActivity?.widgetClicked = true
                    val intent = Intent(this.context, WidgetActivity::class.java)
                    selectedDrawable = this.getDrawable()
                    this.context.startActivity(intent)
                }

                motionDown = false
                motionMove = false
            }

            MotionEvent.ACTION_CANCEL -> {}
        }


        invalidate()

        return true
    }

    override fun surfaceChanged(arg0: SurfaceHolder, arg1: Int, arg2: Int, arg3: Int) {
    }

    override fun surfaceCreated(arg0: SurfaceHolder) {
        // load data from the database
        (Thread(object : Runnable {
            override fun run() {
                drawable?.loadValuesFromDatabase()
                repaint()
            }
        })).start()
    }

    // DIRECT repaint method
    fun repaint2() {
        var c: Canvas? = null
        try {
            c = holder.lockCanvas()
            if (c != null) {
                // enable anti-aliasing
                c.drawFilter = PaintFlagsDrawFilter(1, Paint.ANTI_ALIAS_FLAG)
                // clean background
                val paint = Paint()
                paint.color = drawable?.background?.androidColor ?: android.graphics.Color.WHITE
                c.drawRect(0f, 0f, c.width.toFloat(), c.height.toFloat(), paint)
                // set dimensions
                drawable?.width = width
                drawable?.height = height
                // do the drawing
                drawable?.draw(Graphics(c))
            }
        } catch (e: Exception) {
            Crashlytics.logException(e)
            // ignore
        } finally {
            if (c != null) {
                holder.unlockCanvasAndPost(c)
            }
        }
    }

    // INDIRECT repaint method (using a separate thread
    override fun repaint() {
        if (drawThread?.isRunning != true) {
            // gargabe collect
            System.gc()
            // post a task to the UI thread
            this.post(object : Runnable {
                override fun run() {
                    // create a new drawThread
                    drawThread = DrawThread(holder, context, object : Handler() {
                        override fun handleMessage(m: Message) {
                        }
                    })
                    // call the setter for the pointer to the model
                    if (drawable != null) {
                        drawable?.width = width
                        drawable?.height = height
                        // draw the widget
                        drawThread?.setDrawable(drawable)
                    }
                    // start the thread
                    drawThread?.start()
                }
            })
        }
    }

    override fun surfaceDestroyed(arg0: SurfaceHolder) {
        // stop the drawThread properly
        var retry = true
        while (retry) {
            try {
                // wait for it to finish
                drawThread?.join()
                retry = false
            } catch (e: InterruptedException) {
                // ignore any error
                e.printStackTrace()
            }
        }
        // set it to null, so that a new one can be created in case of a resume
        drawThread = null
        // set parent
        //if(canzeActivity!=null)
        //    canzeActivity.setWidgetClicked(false);
    }

    override fun isClickable(): Boolean {
        return clickable
    }

    override fun setClickable(clickable: Boolean) {
        this.clickable = clickable
    }

    fun setCanzeActivity(canzeActivity: CanzeActivity?) {
        this.canzeActivity = canzeActivity
    }

    companion object {
        // for data sharing
        @JvmField
        var selectedDrawable: Drawable? = null
    }
}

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
import kotlin.math.abs
import lu.fisch.awt.Graphics
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.WidgetActivity
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.DrawSurfaceInterface

class WidgetView :
    SurfaceView,
    DrawSurfaceInterface,
    SurfaceHolder.Callback,
    OnTouchListener {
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

    private var host: WidgetHost? = null

    fun setDrawable(drawable: Drawable) {
        this.drawable = drawable
        // if(drawable.getDrawSurface()==null)
        drawable.drawSurface = this
        repaint()
    }

    fun getDrawable(): Drawable? = drawable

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

        // read attributes: the widget, its colours and fields come from the custom:* attributes
        if (attrs != null) {
            val spec = WidgetSpec.fromAttributes(context, attrs)
            val built = if (spec == null) null else WidgetFactory.create(spec, this)
            if (built != null) {
                drawable = built.drawable
                fieldSID = built.fieldSid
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

        AppLog.d("WidgetView: maskedAction = " + maskedAction)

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
                    host?.widgetClicked = true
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
        (
            Thread(object : Runnable {
                override fun run() {
                    drawable?.loadValuesFromDatabase()
                    repaint()
                }
            })
            ).start()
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
                    drawThread = DrawThread(
                        holder,
                        context,
                        object : Handler() {
                            override fun handleMessage(m: Message) {
                            }
                        },
                    )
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
        // if(canzeActivity!=null)
        //    canzeActivity.setWidgetClicked(false);
    }

    override fun isClickable(): Boolean = clickable

    override fun setClickable(clickable: Boolean) {
        this.clickable = clickable
    }

    fun setCanzeActivity(host: WidgetHost?) {
        this.host = host
    }

    companion object {
        // for data sharing
        @JvmField
        var selectedDrawable: Drawable? = null
    }
}

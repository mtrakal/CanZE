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

import android.content.res.Resources
import android.util.TypedValue
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.Array
import kotlin.Boolean
import kotlin.Exception
import kotlin.IndexOutOfBoundsException
import kotlin.Int
import kotlin.String
import kotlin.math.max
import kotlin.run
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.awt.Polygon
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.classes.TimePoint
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * @author robertfisch
 */
class Timeplot : Drawable {
    protected var values: HashMap<String?, ArrayList<TimePoint?>?> = HashMap<String?, ArrayList<TimePoint?>?>()

    var isBackward: Boolean = true

    constructor() : super()

    constructor(x: Int, y: Int, width: Int, height: Int) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
        // test
    }

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) {
        this.drawSurface = drawSurface
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    fun addValue(fieldSID: String?, value: Double) {
        var iTime = Calendar.getInstance().timeInMillis
        // with the new dongle, fields may come in too fast, so let's
        // make sure we do not get an overflow >> very slow app reaction
        // maximum each second a new value!
        iTime = (iTime / 1000) * 1000

        // AppLog.d(values.size()+"");
        if (!values.containsKey(fieldSID)) values.put(fieldSID, ArrayList<TimePoint?>())

        // don't add every point, but check if for the given second we already have this point
        // remembering more than one point per second is kind of overkill
        // values.get(fieldSID).add(new TimePoint(Calendar.getInstance().getTimeInMillis(), value));

        // if empty, add

        /* TODO  given crashlitics, I think we should sync this block JM */
        val `val` = values.get(fieldSID)
        if (`val` == null) return
        if (`val`.size == 0) {
            `val`.add(TimePoint(iTime, value))
        } else {
            val lastTP = `val`.get(`val`.size - 1)
            // if this is really a new point, add it
            if (lastTP == null || lastTP.date != iTime) {
                `val`.add(TimePoint(iTime, value))
            } else {
                `val`.set(`val`.size - 1, TimePoint(iTime, value))
            }
        }
    }

    private fun getColor(i: Int): Color {
        if (i == 0) {
            return Color.RENAULT_RED
        } else if (i == 1) {
            return Color.BLUE
        } else {
            return Color.GREEN_DARK
        }
    }

    override fun draw(g: Graphics) {
        // background
        g.setColor(background)
        g.fillRect(x, y, width, height)

        // black border
        g.setColor(foreground)
        g.drawRect(x, y, width, height)

        // calculate fill height
        // int fillHeight = (int) ((value-min)/(double)(max-min)*(height-1));
        var barWidth = width - max(g.stringWidth(min.toString() + ""), g.stringWidth(max.toString() + "")) - 10 - 10
        var spaceAlt = max(g.stringWidth(minAlt.toString() + ""), g.stringWidth(maxAlt.toString() + "")) + 10 + 10
        // reduce with if second y-axe is used
        // AppLog.d("Alt: "+minAlt+" - "+maxAlt);
        if (minAlt == 0 && maxAlt == 0) {
            spaceAlt = 0
        }
        barWidth -= spaceAlt

        var sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val graphHeight = height - g.stringHeight(sdf.format(Calendar.getInstance().getTime())) - 15

        // draw the ticks
        var realMaxAlt = maxAlt.toDouble()
        if (minorTicks > 0 || majorTicks > 0) {
            var toTicks = minorTicks
            if (toTicks == 0) toTicks = majorTicks
            val intervals = ((max - min) / toTicks.toDouble())
            val accel = graphHeight.toDouble() / intervals
            var ax: Double
            var ay: Double
            var bx: Double
            var by: Double
            var actual = min
            var actualAlt = minAlt
            var sum = 0
            var i = graphHeight.toDouble()
            while (i >= 0) {
                if (minorTicks > 0) {
                    g.setColor(foreground)
                    ax = (x + width - barWidth - spaceAlt - 5).toDouble()
                    ay = y + i
                    bx = (x + width - barWidth - spaceAlt).toDouble()
                    by = y + i
                    g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())

                    if (spaceAlt != 0) {
                        ax = (x + width - spaceAlt).toDouble()
                        ay = y + i
                        bx = ax + 5
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                    }
                }
                // draw majorTicks
                if (majorTicks != 0 && sum % majorTicks == 0) {
                    if (majorTicks > 0) {
                        g.setColor(intermediate)
                        ax = (x + width - spaceAlt - barWidth - 10).toDouble()
                        ay = y + i
                        bx = (x + width - spaceAlt + (if (spaceAlt != 0) 10 else 0)).toDouble()
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())

                        g.setColor(foreground)
                        ax = (x + width - barWidth - spaceAlt - 10).toDouble()
                        ay = y + i
                        bx = (x + width - barWidth - spaceAlt).toDouble()
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())

                        if (spaceAlt != 0) {
                            ax = (x + width - spaceAlt).toDouble()
                            ay = y + i
                            bx = ax + 10
                            by = y + i
                            g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                        }
                    }

                    // draw String
                    if (isShowLabels) {
                        g.setColor(foreground)
                        g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8f, Resources.getSystem().displayMetrics))
                        var text = (actual).toString() + ""
                        val sw = g.stringWidth(text).toDouble()
                        bx = x + width - barWidth - 16 - sw - spaceAlt
                        by = y + i
                        g.drawString(text, (bx).toInt(), (by + g.stringHeight(text) * (1 - i / graphHeight)).toInt())

                        // alternative labels
                        if (spaceAlt != 0) {
                            text = (actualAlt).toString() + ""
                            // sw = g.stringWidth(text);
                            bx = (x + width - spaceAlt + 16).toDouble()
                            by = y + i
                            g.drawString(text, (bx).toInt(), (by + g.stringHeight(text) * (1 - i / graphHeight)).toInt())
                        }
                    }

                    actual += majorTicks
                    actualAlt += Math.round((maxAlt - minAlt).toDouble() / (max - min) * majorTicks).toInt()
                }
                sum += minorTicks
                i -= accel
            }
            // calculate real max alt
            val altTicks = Math.round((maxAlt - minAlt).toDouble() / (max - min) * majorTicks) / (majorTicks.toDouble() / toTicks)
            realMaxAlt = intervals * altTicks + minAlt
        }

        // draw the vertical grid
        g.setColor(intermediate)
        var start = (Calendar.getInstance().timeInMillis / 1000) // start in seconds
        val interval = 60 / timeScale

        try {
            if (this.isBackward) {
                var list = this.values.get(sids.get(0))
                start = list!!.get(list.size - 1)!!.date / 1000
                for (s in sids.indices) {
                    list = this.values.get(sids.get(s))
                    val thisDate = list!!.get(list.size - 1)!!.date / 1000
                    if (thisDate > start) start = thisDate
                }
                val newStart = start
                run {
                    var x = width - (newStart % interval) - spaceAlt
                    while (x >= width - barWidth - spaceAlt) {
                        g.drawLine(x.toFloat(), 1f, x.toFloat(), (graphHeight + 5).toFloat())
                        x -= interval.toLong()
                    }
                }
            } else {
                var list = this.values.get(sids.get(0))
                start = list!!.get(0)!!.date / 1000
                for (s in sids.indices) {
                    list = this.values.get(sids.get(s))
                    val thisDate = list!!.get(0)!!.date / 1000
                    if (thisDate < start) start = thisDate
                }
                run {
                    var x = (width - barWidth - spaceAlt).toLong()
                    while (x < width - spaceAlt) {
                        g.drawLine(x.toFloat(), 1f, x.toFloat(), (graphHeight + 5).toFloat())
                        x += interval.toLong()
                    }
                }
            }
        } catch (e: Exception) {
            // AppLog.w("Exception: "+e.getMessage());
            run {
                var x = width - (start % interval) - spaceAlt
                while (x >= width - barWidth - spaceAlt) {
                    g.drawLine(x.toFloat(), 1f, x.toFloat(), (graphHeight + 5).toFloat())
                    x -= interval.toLong()
                }
            }
        }

        // draw the graph
        for (s in sids.indices) {
            val sid = sids.get(s)
            // ArrayList<TimePoint> tmpValues = this.values.get(sid);
            // make a shallow copy. this avoids array size changes and thus out of bounds while drawing
            // (Java copied a null list and threw before the empty-list check below could run)
            var tmpValues = this.values.get(sid)?.let { ArrayList<TimePoint?>(it) }

            // setup an empty list if no list has been found
            if (tmpValues == null) {
                tmpValues = ArrayList<TimePoint?>()
                this.values.put(sid, tmpValues)
            }

            g.setColor(foreground)
            g.drawRect(x + width - barWidth - spaceAlt, y, barWidth, graphHeight)
            if (tmpValues.size > 0) {
                val w = barWidth.toDouble() / tmpValues.size
                val h = graphHeight.toDouble() / (max - min)
                val hAlt = graphHeight.toDouble() / (realMaxAlt - minAlt)

                var lastX = Double.NaN
                var lastY = Double.NaN
                g.setColor(getColor(s))

                if (this.isBackward) {
                    val maxTime = start * 1000 // values.get(values.size() - 1).date;

                    for (i in tmpValues.indices.reversed()) {
                        var tp: TimePoint?
                        try {
                            tp = tmpValues.get(i)
                        } catch (e: IndexOutOfBoundsException) {
                            tp = null
                        }

                        if (tp != null && !java.lang.Double.isNaN(tp.value) && tp.date != 0L) {
                            g.setColor(colorRanges.getColor(sid, tp.value, getColor(s))!!)

                            val mx = barWidth - ((maxTime - tp.date) / timeScale / 1000.0)

                            if (mx < 0) {
                                tmpValues.removeAt(i)
                            } else {
                                // determine Y
                                var my: Double
                                // distinct "alt" vs "normal"
                                if (options.getOption(sid) != null &&
                                    options.getOption(sid)!!.contains("alt")
                                ) {
                                    my = graphHeight - (tp.value - minAlt) * hAlt
                                } else {
                                    my = graphHeight - (tp.value - min) * h
                                }

                                // check if y should be fixed: colorline[value-of-y]
                                if ((
                                    options.getOption(sid) != null && !options.getOption(sid)!!.isEmpty() &&
                                        options.getOption(sid)!!.contains("colorline")
                                    )
                                ) {
                                    // parse out position of line

                                    val lineOptions = options.getOption(sid)
                                    var index = lineOptions!!.indexOf("colorline")
                                    index += ("colorline").length + 1
                                    var value = ""
                                    while (index < lineOptions.length && lineOptions.get(index) != ']') {
                                        value += lineOptions.get(index)
                                        index++
                                    }
                                    if (options.getOption(sid) != null &&
                                        options.getOption(sid)!!.contains("alt")
                                    ) {
                                        my = graphHeight - (value.toDouble() - minAlt) * hAlt
                                    } else {
                                        my = graphHeight - (value.toDouble() - min) * h
                                    }
                                }

                                // now get ZY
                                val zy: Double
                                if (options.getOption(sid) != null &&
                                    options.getOption(sid)!!.contains("alt")
                                ) {
                                    zy = graphHeight - (-minAlt) * hAlt
                                } else {
                                    zy = graphHeight - (-min) * h
                                }

                                val rayon = 2

                                if (options.getOption(sid) == null ||
                                    (
                                        options.getOption(sid) != null &&
                                            (options.getOption(sid)!!.isEmpty() || options.getOption(sid)!!.contains("dot"))
                                        )
                                ) {
                                    g.fillOval(
                                        x + width - barWidth + mx.toInt() - rayon - spaceAlt,
                                        y + my.toInt() - rayon,
                                        2 * rayon + 1,
                                        2 * rayon + 1,
                                    )
                                }

                                if (i < tmpValues.size - 1 && (mx != 0.0 || my != 0.0)) {
                                    if (options.getOption(sid) != null &&
                                        options.getOption(sid)!!.contains("full")
                                    ) {
                                        if (!testErrorPoint(lastX, lastY, "last full") && !testErrorPoint(mx, my, "m full")) {
                                            val p = Polygon()
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                y + lastY.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                y + my.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )
                                            g.fillPolygon(p)
                                        }
                                    } else if (options.getOption(sid) != null &&
                                        options.getOption(sid)!!.contains("gradient")
                                    ) {
                                        if (i < tmpValues.size && tmpValues.get(i + 1) != null) {
                                            if (!testErrorPoint(lastX, lastY, "last grad") && !testErrorPoint(mx, my, "m grad")) {
                                                val p = Polygon()
                                                p.addPoint(
                                                    x + width - barWidth + lastX.toInt() - spaceAlt,
                                                    y + lastY.toInt(),
                                                )
                                                p.addPoint(
                                                    x + width - barWidth + mx.toInt() - spaceAlt,
                                                    y + my.toInt(),
                                                )
                                                p.addPoint(
                                                    x + width - barWidth + mx.toInt() - spaceAlt,
                                                    (y + zy).toInt(),
                                                )
                                                p.addPoint(
                                                    x + width - barWidth + lastX.toInt() - spaceAlt,
                                                    (y + zy).toInt(),
                                                )

                                                val colors = colorRanges.getColors(sid)
                                                val spacings = colorRanges.getSpacings(sid, min, max)
                                                if (colors.size == spacings.size) g.setGradient(0, graphHeight, 0, 0, colors, spacings)
                                                g.fillPolygon(p)
                                                g.clearGradient()

                                                // else AppLog.d("size not equal: "+colors.length+"=="+spacings.length);
                                            }
                                        }
                                    } else {
                                        if (!testErrorPoint(mx, my, "m line")) {
                                            g.drawLine(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                y + lastY.toInt(),
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                y + my.toInt(),
                                            )
                                        }
                                    }
                                }
                                lastX = mx
                                lastY = my
                            }
                        }
                    }
                } else { // forward
                    val minTime = start * 1000 // values.get(0).date;

                    for (i in tmpValues.indices) {
                        val tp = tmpValues.get(i)

                        if (tp != null && !java.lang.Double.isNaN(tp.value) && tp.date != 0L) {
                            g.setColor(colorRanges.getColor(sid, tp.value, getColor(s))!!)

                            val mx = ((tp.date - minTime) / timeScale / 1000.0)

                            if (mx <= barWidth) {
                                // ignore point that are out of scope but do not delete them
                                var my = graphHeight - (tp.value - min) * h

                                // check if y should be fixed: colorline[value-of-y]
                                if ((
                                    options.getOption(sid) != null && !options.getOption(sid)!!.isEmpty() &&
                                        options.getOption(sid)!!.contains("colorline")
                                    )
                                ) {
                                    // parse out position of line

                                    val lineOptions = options.getOption(sid)
                                    var index = lineOptions!!.indexOf("colorline")
                                    index += ("colorline").length + 1
                                    var value = ""
                                    while (index < lineOptions.length && lineOptions.get(index) != ']') {
                                        value += lineOptions.get(index)
                                        index++
                                    }
                                    my = graphHeight - (value.toDouble() - min) * h
                                }

                                var zy = graphHeight - (-min) * h

                                // draw on alternate scale if requested
                                if (options.getOption(sid) != null &&
                                    options.getOption(sid)!!.contains("alt")
                                ) {
                                    my = graphHeight - (tp.value - minAlt) * hAlt
                                    zy = graphHeight - (-minAlt) * hAlt
                                }

                                val rayon = 2

                                // AppLog.d("HERE: "+sid+" / "+getOptions().getOption(sid));
                                if (options.getOption(sid) == null ||
                                    (
                                        options.getOption(sid) != null &&
                                            (options.getOption(sid)!!.isEmpty() || options.getOption(sid)!!.contains("dot"))
                                        )
                                ) {
                                    g.fillOval(
                                        x + width - barWidth + mx.toInt() - rayon - spaceAlt,
                                        y + my.toInt() - rayon,
                                        2 * rayon + 1,
                                        2 * rayon + 1,
                                    )
                                }

                                if (i > 0 && (mx != 0.0 || my != 0.0)) {
                                    if (options.getOption(sid) != null &&
                                        options.getOption(sid)!!.contains("full")
                                    ) {
                                        if (!testErrorPoint(lastX, lastY, "last full") && !testErrorPoint(mx, my, "m full")) {
                                            val p = Polygon()
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                y + lastY.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                y + my.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )
                                            g.fillPolygon(p)
                                        }
                                    } else if (options.getOption(sid) != null &&
                                        options.getOption(sid)!!.contains("gradient")
                                    ) {
                                        // if (i < values.size() && values.get(i - 1) != null) {

                                        if (!testErrorPoint(lastX, lastY, "last grad") && !testErrorPoint(mx, my, "m grad")) {
                                            val p = Polygon()
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                y + lastY.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                y + my.toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )
                                            p.addPoint(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                (y + zy).toInt(),
                                            )

                                            val colors = colorRanges.getColors(sid)
                                            val spacings = colorRanges.getSpacings(sid, min, max)
                                            if (colors.size == spacings.size) g.setGradient(0, graphHeight, 0, 0, colors, spacings)
                                            g.fillPolygon(p)
                                            g.clearGradient()

                                            // else AppLog.d("size not equal: "+colors.length+"=="+spacings.length);
                                        }
                                        // }
                                    } else {
                                        if (!testErrorPoint(mx, my, "m line")) {
                                            g.drawLine(
                                                x + width - barWidth + lastX.toInt() - spaceAlt,
                                                y + lastY.toInt(),
                                                x + width - barWidth + mx.toInt() - spaceAlt,
                                                y + my.toInt(),
                                            )
                                        }
                                    }
                                }
                                lastX = mx
                                lastY = my
                            }
                        }
                    }
                }
            }
        }

        // clean bottom
        g.setColor(background)
        g.fillRect(width - barWidth - 2, graphHeight + 1, barWidth + 1, height - graphHeight - 2)

        // draw bottom axis
        var c = 0
        val ts = timeScale

        // draw the horizontal scale
        sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        if (!this.values.isEmpty()) if (this.isBackward) {
            var newStart = (Calendar.getInstance().timeInMillis) // use now as starting
            for (s in sids.indices) { // check all sids in this graph
                val list = this.values.get(sids.get(s)) // get the timepoints of this sid
                if (list != null && !list.isEmpty()) {
                    val tp = list.get(list.size - 1) // get the last one
                    if (tp != null) {
                        if (tp.date > newStart) newStart = tp.date // find the max
                    }
                }
            }
            // long newStart = start*1000;
            // AppLog.d("Start 2: "+sdf.format(newStart));
            run {
                var x = width - (start % interval) - spaceAlt
                while (x >= width - barWidth - spaceAlt) {
                    if (c % (5 * ts) == 0) {
                        g.setColor(foreground)
                        g.drawLine(x.toFloat(), graphHeight.toFloat(), x.toFloat(), (graphHeight + 10).toFloat())
                        val date = sdf.format((newStart - ((newStart % interval)) * timeScale - interval * c * timeScale * 1000))
                        g.drawString(date, (x - g.stringWidth(date) - 4).toFloat(), (height - 2).toFloat())
                    } else {
                        g.setColor(foreground)
                        g.drawLine(x.toFloat(), graphHeight.toFloat(), x.toFloat(), (graphHeight + 3).toFloat())
                    }
                    c++
                    x -= interval.toLong()
                }
            }
        } else { // forward
            var list: ArrayList<TimePoint?>? // = this.values.get(sids.get(0));
            var newStart = (Calendar.getInstance().timeInMillis)
            for (s in sids.indices) { // check all sids in this graph
                list = this.values.get(sids.get(s)) // get the timepoints of this sid
                if (list != null && !list.isEmpty()) {
                    val tp = list.get(0) // get the first one
                    if (tp != null) {
                        if (tp.date < newStart) newStart = tp.date // find the min
                    }
                }
            }
            // AppLog.i("START: "+sdf.format(start));
            // long newStart = start*1000;
            run {
                var x = (width - barWidth - spaceAlt).toLong()
                while (x < width - spaceAlt) {
                    if (c % (5 * ts) == 0) {
                        g.setColor(foreground)
                        g.drawLine(x.toFloat(), graphHeight.toFloat(), x.toFloat(), (graphHeight + 10).toFloat())
                        val date = sdf.format(newStart + (interval * c * timeScale * 1000))
                        g.drawString(date, (x - g.stringWidth(date) - 4).toFloat(), (height - 2).toFloat())
                    } else {
                        g.setColor(foreground)
                        g.drawLine(x.toFloat(), graphHeight.toFloat(), x.toFloat(), (graphHeight + 3).toFloat())
                    }
                    c++
                    x += interval.toLong()
                }
            }
        }

        // draw the title
        if (title != null && title != "") {
            g.setColor(titleColor)
            if (MainActivity.getInstance().isLandscape) {
                g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14f, Resources.getSystem().displayMetrics))
            } else {
                g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, Resources.getSystem().displayMetrics))
            }

            // draw multi-line title
            title = title.replace(" / ", ", ") // let's be lazy
            val parts: Array<String?> = title.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            var tx = x + width - barWidth + 8 - spaceAlt
            for (s in sids.indices) {
                val sid = sids.get(s)
                // ArrayList<TimePoint> tmpValues = this.values.get(sid);tmpValues =
                // no data for this SID yet: nothing to draw (copying null threw in Java too)
                val tmpValues = ArrayList<TimePoint?>(this.values.get(sid) ?: continue)

                val th = g.stringHeight(title)
                val ty = y + th + 4

                if (tmpValues.isEmpty()) {
                    g.setColor(getColor(s))
                } else {
                    g.setColor(colorRanges.getColor(sid, tmpValues.get(tmpValues.size - 1)!!.value, getColor(s))!!)
                }

                if (s < parts.size) {
                    g.drawString(parts[s]!!.trim { it <= ' ' }, tx, ty)
                    tx += g.stringWidth(parts[s]!!.trim { it <= ' ' })
                }

                // draw " / " if needed
                if (s < sids.size - 1) {
                    g.setColor(titleColor)
                    g.drawString(" / ", tx, ty)
                    tx += g.stringWidth(" /-") // " / " will _not_ work!
                }
            }

            /*
            // draw single line title
            int th = g.stringHeight(title);
            int tx = getX()+width-barWidth+8-spaceAlt;
            int ty = getY()+th+4;
            g.drawString(title,tx,ty);
             */
        }

        // draw the value
        if (isShowValue) {
            // g.setTextSize(40);
            if (MainActivity.getInstance().isLandscape) {
                g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 22f, Resources.getSystem().displayMetrics))
            } else {
                g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 18f, Resources.getSystem().displayMetrics))
            }

            val tx = x + width - 8 - spaceAlt
            var ty = y
            val dy = g.stringHeight("Ip") + 4 // full height and undersling
            for (s in sids.indices) {
                val sid = sids.get(s)
                // ArrayList<TimePoint> tmpValues = this.values.get(sid);
                // no data for this SID yet: nothing to draw (copying null threw in Java too)
                val tmpValues = ArrayList<TimePoint?>(this.values.get(sid) ?: continue)

                val field = Fields.instance.getBySID(sid)

                val text: String?

                if (field != null) {
                    text = String.format("%." + field.decimals + "f", field.getValue())
                } else {
                    if (tmpValues.size == 0) {
                        text = "N/A"
                    } else {
                        text = tmpValues.get(tmpValues.size - 1)!!.value.toString()
                    }
                }

                if (tmpValues.isEmpty()) {
                    g.setColor(getColor(s))
                } else {
                    g.setColor(colorRanges.getColor(sid, tmpValues.get(tmpValues.size - 1)!!.value, getColor(s))!!)
                }

                val tw = g.stringWidth(text)
                ty += dy
                g.drawString(text, tx - tw, ty)
            }
        }

        // black border
        g.setColor(foreground)
        g.drawRect(x, y, width, height)
    }

    override fun onFieldUpdateEvent(field: Field) {
        addValue(field.sID, field.getValue())

        super.onFieldUpdateEvent(field)
    }

    override fun dataToJson(): String {
        val gson = Gson()
        return gson.toJson(values.clone())
    }

    override fun dataFromJson(json: String?) {
        val gson = Gson()
        val fooType = object : TypeToken<HashMap<String?, ArrayList<TimePoint?>?>?>() {
        }.type

        values = gson.fromJson<HashMap<String?, ArrayList<TimePoint?>?>>(json, fooType)
    }

    override fun loadValuesFromDatabase() {
        super.loadValuesFromDatabase()

        // values.clear(); // not needed as items will be replaced anyway!
        for (s in sids.indices) {
            val sid = sids.get(s)
            values.put(sid, (CanzeDataSource.instance?.getData(sid) ?: ArrayList()))
        }
    }

    override fun addField(sid: String?) {
        super.addField(sid)
        if (!values.containsKey(sid)) {
            values.put(sid, ArrayList<TimePoint?>())
        }
    }

    // replaces the values and the list of SIDs (dataFromJson only replaces the values)
    fun replaceValues(values: HashMap<String?, ArrayList<TimePoint?>?>) {
        sids.clear()

        sids.addAll(values.keys)

        this.values = values
    }

    private fun testErrorPoint(x: Double, y: Double, er: String?): Boolean {
        val maxdelta = 2.0
        return java.lang.Double.isNaN(x) || java.lang.Double.isNaN(y) || x >= -maxdelta && x <= maxdelta && y >= -maxdelta && y <= maxdelta
        // test for origin (close to 0, 0 to find tringle problem)
        // MainActivity.toast ("x:" + x + ", y:" + y + ", " + er);
    }
}

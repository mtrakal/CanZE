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
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.os.Handler
import android.view.SurfaceHolder
import lu.fisch.awt.Graphics

class DrawThread // get handles to some important objects
    (
    /** Handle to the surface manager object we interact with  */
    private val mSurfaceHolder: SurfaceHolder,
    /** Handle to the application context, used to e.g. fetch Drawables.  */
    private val mContext: Context?,
    /** Message handler used by thread to interact with TextView  */
    private val mHandler: Handler?
) : Thread() {
    // indicates weather we are running or not
    var isRunning: Boolean = false
        private set

    private var drawable: Drawable? = null

    fun setDrawable(item: Drawable?) {
        this.drawable = item
    }


    private fun draw(c: Canvas) {
        if (this.isRunning) {
            // enable anti-aliasing
            c.drawFilter = PaintFlagsDrawFilter(1, Paint.ANTI_ALIAS_FLAG)


            // clean background
            val paint = Paint()
            paint.color = Color.WHITE
            c.drawRect(0f, 0f, c.width.toFloat(), c.height.toFloat(), paint)

            // do your paintings here ...
            drawable?.draw(Graphics(c))
        }
    }

    override fun run() {
        var c: Canvas? = null
        try {
            // get the surface
            c = mSurfaceHolder.lockCanvas()
            synchronized(mSurfaceHolder) {
                if (c != null) {
                    draw(c)
                }
            }
        } finally {
            // do this in a finally so that if an exception is thrown
            // during the above, we don't leave the surface in an
            // inconsistent state
            if (c != null) {
                mSurfaceHolder.unlockCanvasAndPost(c)
            }
            this.isRunning = false
        }
    }

    override fun start() {
        this.isRunning = true
        super.start()
    }
}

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
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.os.Handler
import android.view.SurfaceHolder
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import lu.fisch.canze.ui.components.widgets.WidgetDrawEnv
import lu.fisch.canze.ui.components.widgets.drawWidget

class DrawThread // get handles to some important objects
(
    /** Handle to the surface manager object we interact with  */
    private val mSurfaceHolder: SurfaceHolder,
    /** Handle to the application context, used to e.g. fetch Drawables.  */
    private val mContext: Context?,
    /** Message handler used by thread to interact with TextView  */
    private val mHandler: Handler?,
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
            // the Compose drawing of the widget onto the surface (the same as on the Compose screens)
            val resources = mContext?.resources ?: Resources.getSystem()
            val env = WidgetDrawEnv(screenLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            val size = Size(c.width.toFloat(), c.height.toFloat())
            CanvasDrawScope().draw(Density(resources.displayMetrics.density), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(c), size) {
                // clean background
                drawRect(Color.White)
                drawable?.let { drawWidget(it, env) }
            }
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

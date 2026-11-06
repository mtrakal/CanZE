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
package lu.fisch.awt

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader

class Graphics
    (val canvas: Canvas) {
    private var color = Color.BLACK
    val paint: Paint = Paint()
    private var textSize = 12f

    init {
        paint.setAntiAlias(true)
    }

    val width: Int
        get() = canvas.getWidth()

    val height: Int
        get() = canvas.getHeight()

    fun fillOval(x: Int, y: Int, width: Int, height: Int) {
        fillOval(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat())
    }

    fun fillOval(x: Float, y: Float, width: Float, height: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.FILL)
        val oval = RectF(x, y, x + width, y + height)
        canvas.drawOval(oval, paint)
    }

    fun drawOval(x: Int, y: Int, width: Int, height: Int) {
        drawOval(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat())
    }

    fun drawOval(x: Float, y: Float, width: Float, height: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.STROKE)
        val oval = RectF(x, y, x + width, y + height)
        canvas.drawOval(oval, paint)
    }

    fun fillRect(x: Int, y: Int, width: Int, height: Int) {
        fillRect(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat())
    }

    fun fillRect(x: Float, y: Float, width: Float, height: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.FILL)
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRect(rect, paint)
    }

    fun drawRect(x: Int, y: Int, width: Int, height: Int) {
        drawRect(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat())
    }

    fun drawRect(x: Float, y: Float, width: Float, height: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.STROKE)
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRect(rect, paint)
    }

    fun drawRoundRect(x: Int, y: Int, width: Int, height: Int, rx: Int, ry: Int) {
        drawRoundRect(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), rx.toFloat(), ry.toFloat())
    }

    fun drawRoundRect(x: Float, y: Float, width: Float, height: Float, rx: Float, ry: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.STROKE)
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, rx, ry, paint)
    }

    fun drawLine(x1: Int, y1: Int, x2: Int, y2: Int) {
        drawLine(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat())
    }

    fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.STROKE)
        canvas.drawLine(x1, y1, x2, y2, paint)
    }

    fun drawString(text: String, x: Int, y: Int) {
        drawString(text, x.toFloat(), y.toFloat())
    }

    fun drawString(text: String, x: Float, y: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.FILL)
        canvas.drawText(text, x, y, paint)
    }

    fun drawString(text: String, x: Int, y: Int, size: Int) {
        drawString(text, x.toFloat(), y.toFloat(), size.toFloat())
    }

    fun drawString(text: String, x: Float, y: Float, size: Float) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.FILL)
        paint.setTextSize(size)
        canvas.drawText(text, x, y, paint)
    }

    fun setColor(color: Color) {
        this.color = color
    }

    fun getColor(color: Color?): Color? {
        return color
    }

    fun drawPolygon(p: Polygon) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.STROKE)

        val path = Path()
        path.moveTo(p.get(p.size() - 1).x.toFloat(), p.get(p.size() - 1).y.toFloat())
        for (i in 0..<p.size()) {
            val from = p.get(i)
            path.lineTo(from.x.toFloat(), from.y.toFloat())
        }
        canvas.drawPath(path, paint)
    }

    fun fillPolygon(p: Polygon) {
        paint.setColor(color.androidColor)
        paint.setStyle(Paint.Style.FILL_AND_STROKE)

        val path = Path()
        path.moveTo(p.get(p.size() - 1).x.toFloat(), p.get(p.size() - 1).y.toFloat())
        for (i in 0..<p.size()) {
            val from = p.get(i)
            path.lineTo(from.x.toFloat(), from.y.toFloat())
        }
        canvas.drawPath(path, paint)
    }

    fun setGradient(x1: Int, y1: Int, x2: Int, y2: Int, colors: IntArray, spacings: FloatArray?) {
        val lg = LinearGradient(
            x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(),
            colors,
            spacings,
            Shader.TileMode.REPEAT
        )
        paint.setShader(lg)
    }

    fun clearGradient() {
        paint.setShader(null)
    }


    /*public void fillPolygon(Polygon p, int x1, int y1, int x2, int y2, int[] colors, float[] spacings)
	{
		paint.setColor(color.getAndroidColor());
		paint.setStyle(Paint.Style.FILL_AND_STROKE);

		LinearGradient lg = new LinearGradient(x1, y1, x2, y2,
				colors,
				spacings,
				Shader.TileMode.REPEAT);
		paint.setShader(lg);

		Path path = new Path();
		path.moveTo(p.get(p.size()-1).x,p.get(p.size()-1).y);
		for(int i=0; i<p.size(); i++)
		{
			Point from = p.get(i);
			path.lineTo(from.x,from.y);
		}
		canvas.drawPath(path, paint);

        paint.setShader(null);
	}*/
    fun rotate(degrees: Float, cx: Float, cy: Float) {
        canvas.rotate(degrees, cx, cy)
    }

    /* *********************************
	 * String things ...
	 * *********************************/
    fun setTextSize(textSize: Float) {
        this.textSize = textSize
        paint.setTextSize(textSize)
    }

    fun getTextSize(): Float {
        return paint.getTextSize()
    }

    fun stringWidth(_string: String): Int {
        val bounds = Rect()
        val textPaint = Paint()
        textPaint.setTextSize(textSize)
        textPaint.getTextBounds(_string, 0, _string.length, bounds)
        return bounds.width()
        //return (int) textPaint.measureText(_string);
    }


    fun stringHeight(_string: String): Int {
        var _string = _string
        if (_string == "") _string = "O"
        val bounds = Rect()
        val textPaint = Paint()
        textPaint.setTextSize(textSize)
        textPaint.getTextBounds(_string, 0, _string.length, bounds)
        return bounds.height()
    }
}

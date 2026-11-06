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
package lu.fisch.canze.activities

import android.os.Bundle
import lu.fisch.canze.R
import lu.fisch.canze.widgets.WidgetView

class WidgetActivity : CanzeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        widgetView = true
        widgetClicked = true

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widget)

        val wv = findViewById<WidgetView>(R.id.selectedWidget)
        wv.setClickable(false)
        val selected = WidgetView.selectedDrawable
        if (selected != null) {
            wv.setDrawable(selected)
            selected.field?.let { wv.fieldSID = it.sID }
            setTitle(selected.title)
        }
    }

    override fun initListeners() {}

    override fun onDestroy() {
        val wv = findViewById<WidgetView>(R.id.selectedWidget)
        wv.reset()

        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        widgetClicked = true
    }
}

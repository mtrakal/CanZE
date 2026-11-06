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
package lu.fisch.canze.ui

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import lu.fisch.canze.fragments.CustomFragment
import lu.fisch.canze.fragments.ExperimentalFragment
import lu.fisch.canze.fragments.MainFragment
import lu.fisch.canze.fragments.TechnicalFragment

class AppSectionsPagerAdapter(fm: FragmentManager) : FragmentPagerAdapter(fm, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {
    private val fragments = ArrayList<Fragment>()

    init {
        fragments.add(MainFragment()) // 0
        fragments.add(TechnicalFragment()) // 1
        fragments.add(ExperimentalFragment()) // 2
        fragments.add(CustomFragment()) // 2
    }

    override fun getItem(i: Int): Fragment {
        return fragments.get(i)
    }

    override fun getCount(): Int {
        return fragments.size
    }
}

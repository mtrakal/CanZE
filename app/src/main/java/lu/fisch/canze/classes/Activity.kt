package lu.fisch.canze.classes

import java.util.Locale
import lu.fisch.canze.activities.MainActivity

class Activity(val id: Int, titleId: Int, @JvmField val drawable: Int, @JvmField val classOf: Class<*>?) {
    @JvmField
    val title: String

    /*public Activity(String title, int drawable, Class classOf) {
       this.classOf = classOf;
       this.drawable = drawable;
       this.title = title;
   }*/
    init {
        this.title = MainActivity.getStringSingle(titleId).uppercase(Locale.getDefault())
    }

    override fun toString(): String {
        return title
    }
}

package lu.fisch.canze.actors

import java.io.BufferedReader
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStreamReader
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.Crashlytics


object AssetLoadHelper {
    fun getBufferedReaderFromAsset(asset: String?): BufferedReader? {
        if (asset == null) return null
        try {
            val myContext = MainActivity.getInstance().applicationContext
            // call getAssets() on the private Context myContext
            if (myContext == null) return null
            val assetmanager = myContext.assets
            if (assetmanager == null) return null
            val inputStream = assetmanager.open(asset)

            // BufferedReader handles encoding, default is UTF-8, which is what we use
            val inputStreamReader = InputStreamReader(inputStream)
            return BufferedReader(inputStreamReader)
        } catch (e: FileNotFoundException) {
            // do nothing, so return null
        } catch (e: IOException) {
            Crashlytics.logString("loading asset:[" + asset + "]")
            Crashlytics.logException(e)
        } // Catching null is bad practice, but I have seen one thrown by myContext.getAssets();
        catch (e: NullPointerException) {
            Crashlytics.logString("loading asset:[" + asset + "]")
            Crashlytics.logException(e)
        }

        return null
    }
}

package lu.fisch.canze.actors

/**
 * Created by robertfisch on 30.12.2016.
 */
class StoppableThread(runnable: Runnable?) : Thread(runnable) {
    var isStopped: Boolean = false
        private set

    override fun start() {
        this.isStopped = false
        super.start()
    }

    fun tryToStop() {
        this.isStopped = true
    }
}

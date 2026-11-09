package lu.fisch.canze.interfaces

/** Access to the shared storage: the permission is granted and the storage is mounted. */
interface ExternalStorage {
    val isExternalStorageWritable: Boolean
}

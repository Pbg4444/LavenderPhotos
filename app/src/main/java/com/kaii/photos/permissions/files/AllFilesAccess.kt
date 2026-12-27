package com.kaii.photos.permissions.files

import android.os.Environment

/** whether the user turned on "all files access", in that case there's no need to ask for single files or folders */
fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

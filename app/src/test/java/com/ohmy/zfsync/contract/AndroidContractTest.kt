package com.ohmy.zfsync.contract

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ohmy.zfsync.R
import com.ohmy.zfsync.storage.CameraCredentialsStore
import com.ohmy.zfsync.storage.GalleryPreferencesStore
import com.ohmy.zfsync.storage.SyncPreferencesStore
import com.ohmy.zfsync.storage.ThemeStore
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * What an installed copy of the app relies on staying put across an update, pinned to the files
 * in app/contract: the KMP migration rail (R4) behind "the Android app appears untouched"
 * (docs/kmp/PLAN.md). Moving the stores behind a common interface must keep every preference
 * where existing installs saved it, and moving strings to Compose resources must keep every word.
 *
 * A difference fails with both versions in the message. If it's intended, regenerate the files
 * with -PupdateContract and have a person review the diff: agents never do (see CLAUDE.md).
 * The merged manifest has its own check, the verifyReleaseAndroidContract task.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidContractTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /**
     * Every preference file and key the app writes, with each value's type. Each store's setters
     * are all called, so everything it can write is written, then read back by file name. The
     * file names come from the contract itself: a renamed file reads back empty, and fails.
     */
    @Test
    fun `preferences keep their files, keys and types`() {
        ThemeStore(context).setPaletteName("Newspaper")
        GalleryPreferencesStore(context).apply {
            setCarouselStyle("film_strip")
            setConfirmDelete(false)
            setShowPhotoInfo(false)
            setDateStyle("imprint")
            setHomeLayout("grid")
        }
        SyncPreferencesStore(context).apply {
            setDownloadRaws(true)
            setLastSyncMillis(1L)
        }
        CameraCredentialsStore(context).save("ssid", "password")

        val names = PREFERENCE_FILES
        val actual = names.joinToString("\n") { name ->
            val entries = context.getSharedPreferences(name, Context.MODE_PRIVATE).all.toSortedMap()
            "$name: " + entries.entries.joinToString(", ") { (key, value) -> "$key=${value?.let { it::class.simpleName }}" }
        } + "\n"
        assertContract("preferences.txt", actual)
    }

    /**
     * Every string and plural as the app shows it, placeholders unexpanded, so moving them (to
     * Compose resources, say) can't change a word, an escape or a placeholder unnoticed.
     */
    @Test
    fun `strings keep their text`() {
        val resources = context.resources
        val strings = R.string::class.java.fields.sortedBy { it.name }.map { field ->
            "string ${field.name} = ${resources.getString(field.getInt(null)).escaped()}"
        }
        val plurals = R.plurals::class.java.fields.sortedBy { it.name }.flatMap { field ->
            val id = field.getInt(null)
            // English has "one" and "other"; 1 and 2 pick them.
            listOf(1 to "one", 2 to "other").map { (count, quantity) ->
                "plurals ${field.name}[$quantity] = ${resources.getQuantityText(id, count).toString().escaped()}"
            }
        }
        assertContract("strings.txt", (strings + plurals).joinToString("\n", postfix = "\n"))
    }

    private fun String.escaped() = replace("\\", "\\\\").replace("\n", "\\n")

    private companion object {
        /** The preference files existing installs have; see preferences.txt for what's in each. */
        val PREFERENCE_FILES = listOf("camera_credentials", "gallery", "sync", "theme")
    }
}

/** Unit tests run in the app module's directory. */
private val CONTRACT_DIR = File("contract")

/** Compares [actual] with the contract file [name], or rewrites the file with -PupdateContract. */
internal fun assertContract(name: String, actual: String) {
    val file = File(CONTRACT_DIR, name)
    if (System.getProperty("contract.update") == "true") {
        CONTRACT_DIR.mkdirs()
        file.writeText(actual)
        return
    }
    val expected = if (file.exists()) file.readText() else "(app/contract/$name is missing: run with -PupdateContract)\n"
    assertEquals("app/contract/$name: the Android contract changed (see the class comment)", expected, actual)
}

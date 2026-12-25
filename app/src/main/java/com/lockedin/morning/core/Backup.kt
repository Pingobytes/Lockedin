package com.lockedin.morning.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lockedin.morning.App
import com.lockedin.morning.ui.main.MainActivity
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup and restore everything in one .zip: the database (videos, cards, stats, history),
 * your settings (including AI keys) and the saved lesson material.
 */
object Backup {
    private const val DB = "lockedin.db"
    private const val MARK = "lockedin-backup.txt"

    fun fileName(): String = "LockedIn-backup-${Time.today()}.zip"

    /** Writes the backup to [uri]. Returns the size in KB. */
    fun export(ctx: Context, uri: Uri): Int =
        ctx.contentResolver.openOutputStream(uri)?.use { export(ctx, it) } ?: throw Exception("Couldn't open the file")

    /** [pictures] = also your pictures, your photos of the day and your recordings. The online backup leaves them out. */
    fun export(ctx: Context, out: java.io.OutputStream, pictures: Boolean = true): Int {
        // Move everything from the write-ahead log into the main database file first.
        App.db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        App.settings.sp.edit().commit(); App.lock.sp.edit().commit()
        if(pictures){
            com.lockedin.morning.learn.Workflows.local.edit().commit()
            ctx.getSharedPreferences("projects",0).edit().commit()
        }
        if (pictures) Vault.saw("Backup file", "Complete library")
        var bytes = 0L
        run {
            ZipOutputStream(out.buffered()).use { zip ->
                fun add(name: String, f: File) {
                    if (!f.isFile) return
                    zip.putNextEntry(ZipEntry(name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                    bytes += f.length()
                }
                zip.putNextEntry(ZipEntry(MARK)); zip.write("Locked In backup ${Time.today()} v1\n".toByteArray()); zip.closeEntry()
                BackupIndex.sources(ctx,pictures).forEach{(name,file)->add(name,file)}
            }
        }
        return (bytes / 1024).toInt()
    }

    /** Replaces all data with the backup at [uri], then restarts the app. */
    fun restore(ctx: Context, uri: Uri) =
        ctx.contentResolver.openInputStream(uri)?.use { restore(ctx, it) } ?: throw Exception("Couldn't open the file")

    @Synchronized
    fun restore(ctx: Context, input: java.io.InputStream) {
        val tmp = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try{
        var marked = false
        val seen=mutableSetOf<String>()
        val buffer=ByteArray(32768)
        var total=0L
        val available=(tmp.usableSpace - 32L*1024*1024).coerceAtLeast(0)
        run {
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    require(e.name.length<=2048 && seen.size<25000 && seen.add(e.name)){"Duplicate or oversized backup index"}
                    require(e.name.split('/').none{it.isBlank() || it=="." || it==".."}){"Invalid backup path"}
                    if (e.name == MARK) {
                        val bytes=ByteArray(201)
                        var len=0
                        while(len<bytes.size){
                            val n=zip.read(bytes,len,bytes.size-len)
                            if(n<0)break
                            len+=n
                        }
                        val mark=String(bytes,0,len,Charsets.UTF_8).trim()
                        marked=len<=200 && mark.startsWith("Locked In backup ") && mark.endsWith(" v1")
                        require(marked){"Incompatible backup version. You can inspect the file without restoring."}
                        continue
                    }
                    val out = File(tmp, e.name)
                    // Never write outside the folder (a bad zip could try "../").
                    if (!out.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) continue
                    out.parentFile?.mkdirs()
                    out.outputStream().use { target->
                        while(true){
                            val n=zip.read(buffer)
                            if(n<0)break
                            total+=n
                            require(total<=available/2){"Insufficient space to stage this backup."}
                            target.write(buffer,0,n)
                        }
                    }
                }
            }
        }
        val db = File(tmp, "db/$DB")
        if (!marked || !db.isFile) { tmp.deleteRecursively(); throw Exception("This is not a Locked In backup") }

        com.lockedin.morning.data.AppDb.verifyBackup(ctx,db)
        val prefs=File(tmp,"prefs").listFiles().orEmpty().filter{it.name.endsWith(".xml")}
        for(file in prefs){
            require(file.isFile)
            file.inputStream().use{source->
                val parser=android.util.Xml.newPullParser()
                parser.setInput(source,"UTF-8")
                parser.nextTag()
                require(parser.name=="map"){"Incompatible preference file"}
                while(parser.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {}
            }
        }
        com.lockedin.morning.guard.RuleCheck.marker.writeText("Review after restore")
        check(App.settings.sp.edit().putBoolean("enabled",false).commit())
        App.db.close()
        val dbPath = ctx.getDatabasePath(DB)
        listOf("", "-wal", "-shm", "-journal").forEach { File(dbPath.path + it).delete() }
        db.copyTo(dbPath, overwrite = true)
        prefs.forEach { it.copyTo(File(ctx.dataDir, "shared_prefs/${Profiles.prefs(it.name)}"), overwrite = true) }
        File(tmp, "files").takeIf { it.isDirectory }?.let { src ->
            src.walkTopDown().filter { it.isFile }.forEach { it.copyTo(File(ctx.applicationContext.filesDir, it.relativeTo(src).path), overwrite = true) }
        }
        restart(ctx)
        }finally{tmp.deleteRecursively()}
    }

    /** Restarts the app from a helper in its own process, so nothing old stays in memory. */
    internal fun restart(ctx: Context) {
        ctx.startActivity(Intent(ctx, RestartActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("pid", android.os.Process.myPid()))
    }
}

/** Runs in the ":restart" process: ends the main process, then opens the app again. */
class RestartActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra("pid", -1)
        if (pid > 0) android.os.Process.killProcess(pid)
        android.os.Handler(mainLooper).postDelayed({
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            android.os.Process.killProcess(android.os.Process.myPid())
        }, 400)
    }
}

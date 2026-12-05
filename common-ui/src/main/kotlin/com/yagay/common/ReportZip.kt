package com.yagay.common

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The calling app owns file permissions and user confirmation. Only flat, named report sections. */
object ReportZip {
    @JvmStatic fun write(stream:OutputStream,sections:Map<String,String>){
        require(sections.keys.all { it.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && it!="." && it!=".." })
        ZipOutputStream(stream).use { zip->
            for((name,text) in sections){
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }
}

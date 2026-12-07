package com.schooltoday.app.data.local

import android.content.Context
import com.schooltoday.app.model.AnnouncementCategory
import com.schooltoday.app.model.ClassroomAnnouncement
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomMeetCourse
import com.schooltoday.app.model.ClassroomTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Локальний дисковий кеш завдань Google Classroom (ізольований від шкільного щоденника).
 */
class ClassroomCache(context: Context) {

    private val file = File(context.filesDir, "classroom_cache.json")

    data class Snapshot(
        val assignments: List<ClassroomAssignment>,
        val meetCourses: List<ClassroomMeetCourse>,
        val announcements: List<ClassroomAnnouncement>,
        val savedAtMs: Long,
    )

    suspend fun load(): Snapshot? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val arr = root.optJSONArray("assignments") ?: JSONArray()
            val list = ArrayList<ClassroomAssignment>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tab = runCatching {
                    ClassroomTab.valueOf(o.optString("tab", "ASSIGNED"))
                }.getOrDefault(ClassroomTab.ASSIGNED)
                val attArr = o.optJSONArray("attachments") ?: JSONArray()
                val attachments = ArrayList<ClassroomAttachment>(attArr.length())
                for (j in 0 until attArr.length()) {
                    val ao = attArr.optJSONObject(j) ?: continue
                    val type = runCatching {
                        ClassroomAttachmentType.valueOf(ao.optString("type", "LINK"))
                    }.getOrDefault(ClassroomAttachmentType.LINK)
                    attachments.add(
                        ClassroomAttachment(
                            title = ao.optString("title"),
                            url = ao.optString("url"),
                            type = type,
                        ),
                    )
                }
                list.add(
                    ClassroomAssignment(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        courseName = o.optString("courseName"),
                        dueText = o.optString("dueText"),
                        url = o.optString("url"),
                        tab = tab,
                        description = o.optString("description"),
                        attachments = attachments,
                    ),
                )
            }
            val meetArr = root.optJSONArray("meetCourses") ?: JSONArray()
            val meetCourses = ArrayList<ClassroomMeetCourse>(meetArr.length())
            for (i in 0 until meetArr.length()) {
                val mo = meetArr.optJSONObject(i) ?: continue
                meetCourses.add(
                    ClassroomMeetCourse(
                        id = mo.optString("id"),
                        courseName = mo.optString("courseName"),
                        meetUrl = mo.optString("meetUrl"),
                        courseUrl = mo.optString("courseUrl"),
                    ),
                )
            }
            val annArr = root.optJSONArray("announcements") ?: JSONArray()
            val announcements = ArrayList<ClassroomAnnouncement>(annArr.length())
            for (i in 0 until annArr.length()) {
                val ao = annArr.optJSONObject(i) ?: continue
                val cat = runCatching {
                    AnnouncementCategory.valueOf(ao.optString("category", "GENERAL"))
                }.getOrDefault(AnnouncementCategory.GENERAL)
                val attArr = ao.optJSONArray("attachments") ?: JSONArray()
                val attachments = ArrayList<ClassroomAttachment>(attArr.length())
                for (j in 0 until attArr.length()) {
                    val atto = attArr.optJSONObject(j) ?: continue
                    val type = runCatching {
                        ClassroomAttachmentType.valueOf(atto.optString("type", "LINK"))
                    }.getOrDefault(ClassroomAttachmentType.LINK)
                    attachments.add(
                        ClassroomAttachment(
                            title = atto.optString("title"),
                            url = atto.optString("url"),
                            type = type,
                        ),
                    )
                }
                announcements.add(
                    ClassroomAnnouncement(
                        id = ao.optString("id"),
                        courseName = ao.optString("courseName"),
                        author = ao.optString("author"),
                        dateText = ao.optString("dateText"),
                        text = ao.optString("text"),
                        category = cat,
                        courseUrl = ao.optString("courseUrl"),
                        attachments = attachments,
                    ),
                )
            }
            Snapshot(
                assignments = list,
                meetCourses = meetCourses,
                announcements = announcements,
                savedAtMs = root.optLong("savedAtMs", 0L),
            )
        }.getOrNull()
    }

    suspend fun save(
        assignments: List<ClassroomAssignment>,
        meetCourses: List<ClassroomMeetCourse>,
        announcements: List<ClassroomAnnouncement> = emptyList(),
    ) = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("savedAtMs", System.currentTimeMillis())
            put(
                "announcements",
                JSONArray().apply {
                    announcements.forEach { a ->
                        put(
                            JSONObject().apply {
                                put("id", a.id)
                                put("courseName", a.courseName)
                                put("author", a.author)
                                put("dateText", a.dateText)
                                put("text", a.text)
                                put("category", a.category.name)
                                put("courseUrl", a.courseUrl)
                                put(
                                    "attachments",
                                    JSONArray().apply {
                                        a.attachments.forEach { att ->
                                            put(
                                                JSONObject().apply {
                                                    put("title", att.title)
                                                    put("url", att.url)
                                                    put("type", att.type.name)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
            put(
                "meetCourses",
                JSONArray().apply {
                    meetCourses.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("id", m.id)
                                put("courseName", m.courseName)
                                put("meetUrl", m.meetUrl)
                                put("courseUrl", m.courseUrl)
                            },
                        )
                    }
                },
            )
            put(
                "assignments",
                JSONArray().apply {
                    assignments.forEach { item ->
                        put(
                            JSONObject().apply {
                                put("id", item.id)
                                put("title", item.title)
                                put("courseName", item.courseName)
                                put("dueText", item.dueText)
                                put("url", item.url)
                                put("tab", item.tab.name)
                                put("description", item.description)
                                put(
                                    "attachments",
                                    JSONArray().apply {
                                        item.attachments.forEach { att ->
                                            put(
                                                JSONObject().apply {
                                                    put("title", att.title)
                                                    put("url", att.url)
                                                    put("type", att.type.name)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }
}

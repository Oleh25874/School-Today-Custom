package com.schooltoday.app.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomCourse
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.model.StreamPost
import com.schooltoday.app.model.StreamPostType
import com.schooltoday.app.ui.screens.ClassroomUrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Локальний дисковий кеш Google Classroom (ізольований від шкільного щоденника).
 * Потокобезпечний через [Mutex] і виконує I/O строго на [Dispatchers.IO].
 */
class ClassroomCache(context: Context) {

    private val file = File(context.filesDir, "classroom_cache.json")
    private val streamsDir = File(context.filesDir, "classroom_streams")
    private val mutex = Mutex()

    companion object {
        private const val MIN_SUPPORTED_CACHE_VERSION = 3
        private const val CACHE_VERSION = 4
    }

    @Immutable
    data class CourseStreamSnapshot(
        val courseId: String,
        val meetUrl: String,
        val posts: List<StreamPost>,
        val savedAtMs: Long,
    )

    @Immutable
    data class Snapshot(
        val courses: List<ClassroomCourse>,
        val streamsByCourse: Map<String, List<StreamPost>>,
        val assignments: List<ClassroomAssignment>,
        val savedAtMs: Long,
    )

    suspend fun load(): Snapshot? = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            runCatching {
                val root = JSONObject(file.readText(Charsets.UTF_8))
                if (root.optInt("version", 1) < MIN_SUPPORTED_CACHE_VERSION) {
                    return@withContext null
                }

                val courses = parseCourses(root.optJSONArray("courses"))
                val streamsByCourse = parseStreams(root.optJSONObject("streamsByCourse"))
                val assignments = parseAssignments(root.optJSONArray("assignments"))

                Snapshot(
                    courses = courses,
                    streamsByCourse = streamsByCourse,
                    assignments = assignments,
                    savedAtMs = root.optLong("savedAtMs", 0L),
                )
            }.getOrNull()
        }
    }

    suspend fun save(
        courses: List<ClassroomCourse>,
        streamsByCourse: Map<String, List<StreamPost>>,
        assignments: List<ClassroomAssignment>,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val root = JSONObject().apply {
                put("version", CACHE_VERSION)
                put("savedAtMs", System.currentTimeMillis())
                put("courses", serializeCourses(courses))
                put("streamsByCourse", serializeStreams(streamsByCourse))
                put("assignments", serializeAssignments(assignments))
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    /**
     * Швидке читання кешу стрічки конкретного курсу для stale-while-revalidate.
     */
    suspend fun loadCourseStream(courseId: String): CourseStreamSnapshot? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val streamFile = courseStreamFile(courseId)
            if (!streamFile.exists()) return@withContext null
            runCatching {
                val root = JSONObject(streamFile.readText(Charsets.UTF_8))
                val postsArr = root.optJSONArray("posts")
                CourseStreamSnapshot(
                    courseId = courseId,
                    meetUrl = root.optString("meetUrl"),
                    posts = parseStreamPostArray(courseId, postsArr),
                    savedAtMs = root.optLong("savedAtMs", 0L),
                )
            }.getOrNull()
        }
    }

    /**
     * Атомарне збереження кешу стрічки окремого курсу.
     */
    suspend fun saveCourseStream(
        courseId: String,
        meetUrl: String,
        posts: List<StreamPost>,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!streamsDir.exists()) streamsDir.mkdirs()
            val target = courseStreamFile(courseId)
            val root = JSONObject().apply {
                put("version", CACHE_VERSION)
                put("courseId", courseId)
                put("meetUrl", meetUrl)
                put("savedAtMs", System.currentTimeMillis())
                put("posts", serializeStreamPostArray(posts))
            }
            val tmp = File(streamsDir, "${target.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun courseStreamFile(courseId: String): File {
        val safeId = courseId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(streamsDir, "stream_$safeId.json")
    }

    private fun parseCourses(arr: JSONArray?): List<ClassroomCourse> {
        if (arr == null) return emptyList()
        val list = ArrayList<ClassroomCourse>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val title = o.optString("title")
            val url = o.optString("courseUrl")
            if (id.isBlank() || title.isBlank() || url.isBlank()) continue
            list.add(
                ClassroomCourse(
                    id = id,
                    title = title,
                    subtitle = o.optString("subtitle"),
                    teacherName = o.optString("teacherName"),
                    courseUrl = url,
                    meetUrl = o.optString("meetUrl"),
                    bannerColorIndex = o.optInt("bannerColorIndex", 0),
                ),
            )
        }
        return list
    }

    private fun parseStreams(obj: JSONObject?): Map<String, List<StreamPost>> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, List<StreamPost>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val courseId = keys.next()
            val arr = obj.optJSONArray(courseId) ?: continue
            result[courseId] = parseStreamPostArray(courseId, arr)
        }
        return result
    }

    private fun parseStreamPostArray(courseId: String, arr: JSONArray?): List<StreamPost> {
        if (arr == null) return emptyList()
        val posts = ArrayList<StreamPost>(arr.length())
        for (i in 0 until arr.length()) {
            val po = arr.optJSONObject(i) ?: continue
            val type = runCatching {
                StreamPostType.valueOf(po.optString("type", "ANNOUNCEMENT"))
            }.getOrDefault(StreamPostType.ANNOUNCEMENT)
            val statusRaw = po.optString("status")
            val status = if (statusRaw.isNotBlank()) {
                runCatching { ClassroomTab.valueOf(statusRaw) }.getOrNull()
            } else {
                null
            }
            val imgsArr = po.optJSONArray("imageUrls") ?: JSONArray()
            val imageUrls = ArrayList<String>(imgsArr.length())
            for (j in 0 until imgsArr.length()) {
                val img = ClassroomUrlUtils.upgradeClassroomImageUrl(imgsArr.optString(j))
                if (img.isNotBlank() && img !in imageUrls) imageUrls.add(img)
            }
            posts.add(
                StreamPost(
                    id = po.optString("id"),
                    courseId = po.optString("courseId", courseId),
                    type = type,
                    author = po.optString("author"),
                    dateText = po.optString("dateText"),
                    title = po.optString("title"),
                    text = po.optString("text"),
                    assignmentUrl = po.optString("assignmentUrl"),
                    status = status,
                    imageUrls = imageUrls,
                    attachments = parseAttachments(po.optJSONArray("attachments")),
                ),
            )
        }
        return posts
    }

    private fun parseAssignments(arr: JSONArray?): List<ClassroomAssignment> {
        if (arr == null) return emptyList()
        val list = ArrayList<ClassroomAssignment>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tab = runCatching {
                ClassroomTab.valueOf(o.optString("tab", "ASSIGNED"))
            }.getOrDefault(ClassroomTab.ASSIGNED)
            list.add(
                ClassroomAssignment(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    courseName = o.optString("courseName"),
                    courseId = o.optString("courseId"),
                    publishedDate = o.optString("publishedDate"),
                    dueText = o.optString("dueText"),
                    pointsText = o.optString("pointsText"),
                    url = o.optString("url"),
                    tab = tab,
                    description = o.optString("description"),
                    attachments = parseAttachments(o.optJSONArray("attachments")),
                ),
            )
        }
        return list
    }

    private fun parseAttachments(arr: JSONArray?): List<ClassroomAttachment> {
        if (arr == null) return emptyList()
        val attachments = ArrayList<ClassroomAttachment>(arr.length())
        for (j in 0 until arr.length()) {
            val ao = arr.optJSONObject(j) ?: continue
            val type = runCatching {
                ClassroomAttachmentType.valueOf(ao.optString("type", "LINK"))
            }.getOrDefault(ClassroomAttachmentType.LINK)
            attachments.add(
                ClassroomAttachment(
                    title = ao.optString("title"),
                    url = ao.optString("url"),
                    type = type,
                    thumbnailUrl = ClassroomUrlUtils.upgradeClassroomImageUrl(ao.optString("thumbnailUrl")),
                ),
            )
        }
        return attachments
    }

    private fun serializeCourses(courses: List<ClassroomCourse>): JSONArray = JSONArray().apply {
        courses.forEach { c ->
            put(
                JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("subtitle", c.subtitle)
                    put("teacherName", c.teacherName)
                    put("courseUrl", c.courseUrl)
                    put("meetUrl", c.meetUrl)
                    put("bannerColorIndex", c.bannerColorIndex)
                },
            )
        }
    }

    private fun serializeStreams(streamsByCourse: Map<String, List<StreamPost>>): JSONObject =
        JSONObject().apply {
            streamsByCourse.forEach { (courseId, posts) ->
                put(courseId, serializeStreamPostArray(posts))
            }
        }

    private fun serializeStreamPostArray(posts: List<StreamPost>): JSONArray = JSONArray().apply {
        posts.forEach { post ->
            put(
                JSONObject().apply {
                    put("id", post.id)
                    put("courseId", post.courseId)
                    put("type", post.type.name)
                    put("author", post.author)
                    put("dateText", post.dateText)
                    put("title", post.title)
                    put("text", post.text)
                    put("assignmentUrl", post.assignmentUrl)
                    put("status", post.status?.name.orEmpty())
                    put(
                        "imageUrls",
                        JSONArray().apply {
                            post.imageUrls.forEach { put(it) }
                        },
                    )
                    put("attachments", serializeAttachments(post.attachments))
                },
            )
        }
    }

    private fun serializeAssignments(assignments: List<ClassroomAssignment>): JSONArray =
        JSONArray().apply {
            assignments.forEach { item ->
                put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("courseName", item.courseName)
                        put("courseId", item.courseId)
                        put("publishedDate", item.publishedDate)
                        put("dueText", item.dueText)
                        put("pointsText", item.pointsText)
                        put("url", item.url)
                        put("tab", item.tab.name)
                        put("description", item.description)
                        put("attachments", serializeAttachments(item.attachments))
                    },
                )
            }
        }

    private fun serializeAttachments(attachments: List<ClassroomAttachment>): JSONArray =
        JSONArray().apply {
            attachments.forEach { att ->
                put(
                    JSONObject().apply {
                        put("title", att.title)
                        put("url", att.url)
                        put("type", att.type.name)
                        put("thumbnailUrl", att.thumbnailUrl)
                    },
                )
            }
        }
}

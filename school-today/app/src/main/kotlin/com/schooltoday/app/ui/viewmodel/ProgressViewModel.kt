package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.MarkBucketCount
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.ProgressSnapshot
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.SubjectProgress
import com.schooltoday.app.model.extractSubjectReportCardMarks
import com.schooltoday.app.model.toProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Успішність»: середні бали, розподіл оцінок і відвідуваність за семестрами.
 * Дані ті самі, що й у щоденнику (`GetPupilProgress`), тож окремий запит не
 * потрібен — лічильники перераховуються на місці.
 */
@Immutable
data class ProgressUiState(
    val periods: List<StudyPeriod> = emptyList(),
    val selectedPeriodId: Int? = null,
    val subjects: List<SubjectProgress> = emptyList(),
    val buckets: List<MarkBucketCount> = emptyList(),
    val average: Double? = null,
    val averageLabel: String = "—",
    val marksCount: Int = 0,
    val missedCount: Int = 0,
    val attendance: Double? = null,
    val hideAverage: Boolean = false,
    val isAccumulating: Boolean = false,
    /** Обраний предмет, чиї оцінки показуємо на екрані оцінок предмета. */
    val selectedSubjectId: Int = -1,
    /** Назва обраного предмета для заголовка екрана оцінок. */
    val selectedSubjectName: String = "",
    /** Індивідуальні оцінки обраного предмета (з GetPupilProgress). */
    val selectedSubjectMarks: List<MarkEntry> = emptyList(),
    /** Усі типи робіт, що трапляються в обраному предметі — для фільтра. */
    val selectedSubjectMarkTypes: List<String> = emptyList(),
    /** Обраний тип роботи; null — показувати всі оцінки. */
    val selectedMarkType: String? = null,
    /** Оцінка за I семестр із табеля для обраного предмета. */
    val selectedSubjectFirstSemesterMark: Int? = null,
    /** Оцінка за II семестр із табеля для обраного предмета (якщо вже виставлена). */
    val selectedSubjectSecondSemesterMark: Int? = null,
    /** Назва документа-табеля, з якого підтягнуто оцінку. */
    val selectedSubjectEvaluationSource: String? = null,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    val isInitialLoading: Boolean get() = isLoading && periods.isEmpty() && subjects.isEmpty()
}

class ProgressViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var snapshot: ProgressSnapshot? = null
    private var diarySnapshot: DiarySnapshot? = null
    private var evaluationSnapshot: EvaluationSnapshot? = null

    private val _state = MutableStateFlow(ProgressUiState())
    val state: StateFlow<ProgressUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val data = repository.diaries()
                diarySnapshot = data
                evaluationSnapshot = runCatching { repository.evaluations() }.getOrNull()
                val progressData = data.toProgress()
                snapshot = progressData
                val preferred = _state.value.selectedPeriodId
                    ?.takeIf { id -> progressData.periods.any { it.id == id } }
                    ?: progressData.currentPeriodId
                    ?: progressData.periods.lastOrNull()?.id
                var newState = applyPeriod(preferred, progressData)
                // Після завантаження даних відновлюємо вибраний предмет (якщо він є),
                // щоб оцінки предмета у SubjectGradesScreen не зникли при перезавантаженні.
                if (_state.value.selectedSubjectId != -1) {
                    val subjectId = _state.value.selectedSubjectId
                    val entry = entryForSubject(subjectId, preferred)
                    val marks = entry?.marks.orEmpty()
                    val subjectName = entry?.subject.orEmpty()
                    val reportMarks = extractSubjectReportCardMarks(
                        snapshot = evaluationSnapshot,
                        subjectId = subjectId,
                        subjectName = subjectName,
                    )
                    newState = newState.copy(
                        selectedSubjectId = subjectId,
                        selectedSubjectName = subjectName,
                        selectedSubjectMarks = marks,
                        selectedSubjectMarkTypes = marks
                            .mapNotNull { it.type?.takeIf { t -> t.isNotBlank() } }
                            .distinct(),
                        selectedSubjectFirstSemesterMark = reportMarks.firstSemester,
                        selectedSubjectSecondSemesterMark = reportMarks.secondSemester,
                        selectedSubjectEvaluationSource = reportMarks.sourceName,
                    )
                }
                _state.value = newState
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    private fun entryForSubject(subjectId: Int, periodId: Int? = _state.value.selectedPeriodId) =
        diarySnapshot?.entries?.firstOrNull { it.id == subjectId && (periodId == null || it.periodId == periodId) }
            ?: diarySnapshot?.entries?.firstOrNull { it.id == subjectId }

    /** Returns individual marks for a subject (from GetPupilProgress DiaryDisciplinePeriodList.Marks). */
    fun marksForSubject(subjectId: Int): List<MarkEntry> {
        return entryForSubject(subjectId)?.marks.orEmpty()
    }

    /** Обирає предмет для перегляду його індивідуальних оцінок. */
    fun selectSubject(subjectId: Int) {
        val entry = entryForSubject(subjectId)
        val marks = entry?.marks.orEmpty()
        val subjectName = entry?.subject.orEmpty()
        // Типи робіт («Тематична», «Контрольна робота»…) — для фільтра на екрані.
        val types = marks.mapNotNull { it.type?.takeIf { t -> t.isNotBlank() } }.distinct()
        val reportMarks = extractSubjectReportCardMarks(
            snapshot = evaluationSnapshot,
            subjectId = subjectId,
            subjectName = subjectName,
        )
        _state.value = _state.value.copy(
            selectedSubjectId = subjectId,
            selectedSubjectName = subjectName,
            selectedSubjectMarks = marks,
            selectedSubjectMarkTypes = types,
            selectedMarkType = null,
            selectedSubjectFirstSemesterMark = reportMarks.firstSemester,
            selectedSubjectSecondSemesterMark = reportMarks.secondSemester,
            selectedSubjectEvaluationSource = reportMarks.sourceName,
        )
    }

    /** Обирає тип роботи для фільтра оцінок; null — показувати всі. */
    fun selectMarkType(type: String?) {
        _state.value = _state.value.copy(selectedMarkType = type)
    }

    fun selectPeriod(periodId: Int) {
        val data = snapshot ?: return
        if (periodId == _state.value.selectedPeriodId) return
        _state.value = applyPeriod(periodId, data)
    }

    /** Перераховує підсумки для обраного семестру. */
    private fun applyPeriod(periodId: Int?, data: ProgressSnapshot): ProgressUiState {
        val subjects = periodId?.let { id ->
            data.subjects.filter { it.periodId == id }
        }.orEmpty()

        val marksCount = subjects.sumOf { it.marksCount }
        val weighted = subjects.filter { it.average != null && it.marksCount > 0 }
        val average = when {
            weighted.isNotEmpty() ->
                weighted.sumOf { (it.average ?: 0.0) * it.marksCount } / weighted.sumOf { it.marksCount }
            subjects.any { it.average != null } ->
                subjects.mapNotNull { it.average }.average()
            else -> null
        }
        val attendanceValues = subjects.mapNotNull { it.attendance }

        return ProgressUiState(
            periods = data.periods,
            selectedPeriodId = periodId,
            subjects = subjects.sortedByDescending { it.average ?: -1.0 },
            buckets = subjects.flatMap { it.buckets }
                .groupBy { it.bucket }
                .map { (bucket, entries) -> MarkBucketCount(bucket, entries.sumOf { it.count }) }
                .sortedByDescending { it.count },
            average = average,
            averageLabel = average?.let {
                String.format(java.util.Locale.forLanguageTag("uk"), "%.1f", it)
            } ?: "—",
            marksCount = marksCount,
            missedCount = subjects.sumOf { it.missedCount },
            attendance = attendanceValues.takeIf { it.isNotEmpty() }?.average(),
            hideAverage = data.hideAverage,
            isAccumulating = data.isAccumulating,
            isLoading = false,
        )
    }
}

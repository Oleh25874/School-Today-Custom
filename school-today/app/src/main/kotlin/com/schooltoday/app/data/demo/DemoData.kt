package com.schooltoday.app.data.demo

import com.schooltoday.app.model.AttendanceDay
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.CalendarEventType
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ChildInfo
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.EvaluationColumn
import com.schooltoday.app.model.EvaluationDocument
import com.schooltoday.app.model.EvaluationKind
import com.schooltoday.app.model.EvaluationRow
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.PeriodRange
import com.schooltoday.app.model.ReportTypeOption
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.SchoolReport
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.ClassReaction
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RewardEntry
import com.schooltoday.app.model.RewardGroup
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import java.time.LocalDate

class DemoData {

    val currentUser = UserProfile(
        id = "p_101",
        name = "Олена Мельник",
        email = "olena.melnyk@school-today.com",
        roleName = "Батько / Мати",
        schoolName = "Ліцей №157 м. Києва",
        className = "7-Б клас",
        children = listOf(
            ChildInfo("c_1", "Максим Мельник", "7-Б клас", "Ліцей №157 м. Києва"),
            ChildInfo("c_2", "Софія Мельник", "3-А клас", "Ліцей №157 м. Києва"),
        ),
        selectedChildId = "c_1",
    )

    /** Клас обраної дитини: демо-список для екрана «Клас». */
    val schoolClass = SchoolClass(
        id = 7,
        name = "7-Б клас",
        pupils = listOf(
            Classmate(101, "Максим Мельник", isMine = true),
            Classmate(102, "Аліна Бондаренко"),
            Classmate(103, "Артем Василенко"),
            Classmate(104, "Вікторія Гаврилюк"),
            Classmate(105, "Данило Гончар"),
            Classmate(106, "Єва Гриценко"),
            Classmate(107, "Ілля Демченко"),
            Classmate(108, "Каміла Захарченко"),
            Classmate(109, "Кирило Іваненко"),
            Classmate(110, "Ліліана Ковальчук"),
            Classmate(111, "Марко Кравченко"),
            Classmate(112, "Мілана Лисенко"),
            Classmate(113, "Назар Марченко"),
            Classmate(114, "Олександра Мельник"),
            Classmate(115, "Петро Олійник"),
            Classmate(116, "Софія Павленко"),
            Classmate(117, "Тимур Романюк"),
            Classmate(118, "Юлія Савченко"),
        ),
    )

    val baseDate: LocalDate = LocalDate.now()

    /** Заохочення: бали за уроки, активність і поведінку. */
    val rewards = RewardsSnapshot(
        groups = listOf(
            RewardGroup(
                name = "",
                entries = listOf(
                    RewardEntry("Математика", 2.0, baseDate),
                    RewardEntry("Українська мова", 1.0, baseDate.minusDays(1)),
                    RewardEntry("Фізика", 1.0, baseDate.minusDays(2)),
                    RewardEntry("Англійська мова", 2.0, baseDate.minusDays(3)),
                ),
            ),
            RewardGroup(
                name = "Активність",
                entries = listOf(
                    RewardEntry(
                        title = "Активність",
                        points = 5.0,
                        date = baseDate.minusDays(2),
                        author = "Коваленко О. М.",
                        comment = "Участь у шкільній олімпіаді з математики",
                    ),
                    RewardEntry(
                        title = "Активність",
                        points = 3.0,
                        date = baseDate.minusDays(5),
                        author = "Шевченко Т. Г.",
                        comment = "Допомога шкільній бібліотеці",
                    ),
                ),
            ),
            RewardGroup(
                name = "Поведінка",
                entries = listOf(
                    RewardEntry(
                        title = "Поведінка",
                        points = 2.0,
                        date = baseDate.minusDays(4),
                        author = "Коваленко О. М.",
                        comment = "Чергування в їдальні",
                    ),
                    RewardEntry(
                        title = "Поведінка",
                        points = -1.0,
                        date = baseDate.minusDays(7),
                        author = "Коваленко О. М.",
                        comment = "Запізнення на перший урок",
                    ),
                ),
            ),
        ),
    )

    /** Класна стіна: повідомлення класного керівника. */
    val classMessages = listOf(
        ClassMessage(
            id = 1,
            header = "Екскурсія до музею",
            message = "У п’ятницю, 20 листопада, 7-Б їде до Національного музею " +
                "історії України. Збір о 08:15 біля головного входу, повернення " +
                "орієнтовно о 14:00. Візьміть із собою перекус і воду.",
            sender = "Коваленко О. М.",
            created = baseDate,
            isLesson = false,
            reactions = listOf(
                ClassReaction("👍", 12),
                ClassReaction("❤️", 5),
            ),
            attachments = 1,
        ),
        ClassMessage(
            id = 2,
            header = "Зміна в розкладі",
            message = "Завтра фізика буде в кабінеті 214 замість 108. " +
                "Підручники й зошити — як звичайно.",
            sender = "Бойко В. П.",
            created = baseDate.minusDays(1),
            isLesson = true,
            reactions = listOf(ClassReaction("👌", 7)),
            attachments = 0,
        ),
        ClassMessage(
            id = 3,
            header = "",
            message = "Дякую всім, хто долучився до збору макулатури! " +
                "Разом ми зібрали 240 кг — це другий результат у школі.",
            sender = "Коваленко О. М.",
            created = baseDate.minusDays(3),
            isLesson = false,
            reactions = listOf(
                ClassReaction("🎉", 18),
                ClassReaction("👏", 9),
            ),
            attachments = 0,
        ),
    )

    /** Оголошення школи для головної. */
    val news = listOf(
        NewsItem(
            id = 1,
            title = "Тиждень математики",
            message = "З 16 по 20 листопада в ліцеї проходить тиждень математики: " +
                "олімпіада, квест і виставка проєктів. Розклад заходів — на стенді " +
                "біля кабінету 302.",
            author = "Адміністрація ліцею",
            published = baseDate,
            isNew = true,
        ),
        NewsItem(
            id = 2,
            title = "Батьківські збори 7-Б",
            message = "У четвер, 19 листопада, о 18:00 відбудуться батьківські збори " +
                "в кабінеті 210. Просимо підтвердити присутність у класного керівника.",
            author = "Коваленко О. М.",
            published = baseDate.minusDays(1),
            isNew = true,
        ),
        NewsItem(
            id = 3,
            title = "Оновлено розклад дзвінків",
            message = "З понеділка діє новий розклад дзвінків: перший урок починається " +
                "о 08:30. Перевірте зміни в календарі.",
            author = "Адміністрація ліцею",
            published = baseDate.minusDays(4),
        ),
    )

    /** Ті самі семестри, що їх віддає сервер: ID + підпис. */
    val periods: List<StudyPeriod> = listOf(
        StudyPeriod(1, "I семестр"),
        StudyPeriod(2, "II семестр"),
        StudyPeriod(3, "Річна"),
    )

    val currentPeriodId: Int = 1

    val weekSchedule: List<DaySchedule> = listOf(
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 1),
            dayOfWeekName = "Понеділок",
            lessons = listOf(
                Lesson(1, 1, "08:30", "09:15", "Алгебра", "302", "Коваленко О. М.", "Квадратні рівняння", "Вправа 245, 247"),
                Lesson(2, 2, "09:25", "10:10", "Українська мова", "210", "Шевченко Т. Г.", "Відокремлені члени речення", "Параграф 14, вправа 112"),
                Lesson(3, 3, "10:30", "11:15", "Фізика", "104", "Бойко В. П.", "Закон Гука. Сила пружності", "Читати §18, розв'язати задачу 3"),
                Lesson(4, 4, "11:35", "12:20", "Історія України", "405", "Бондаренко І. С.", "Люблінська унія 1569 р.", "Конспект §9"),
                Lesson(5, 5, "12:40", "13:25", "Англійська мова", "312", "Smith J.", "Present Perfect vs Past Simple", "Ex. 4 p. 56"),
            ),
        ),
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 2),
            dayOfWeekName = "Вівторок",
            lessons = listOf(
                Lesson(6, 1, "08:30", "09:15", "Геометрія", "302", "Коваленко О. М.", "Паралельні прямі", "№ 180, 183"),
                Lesson(7, 2, "09:25", "10:10", "Біологія", "201", "Мельник Н. В.", "Будова клітини рослин", "Лабораторна робота №3"),
                Lesson(8, 3, "10:30", "11:15", "Хімія", "205", "Франко О. І.", "Періодичний закон Д. І. Менделєєва", "Читати §12"),
                Lesson(9, 4, "11:35", "12:20", "Зарубіжна література", "214", "Леся У.", "Балади Роберта Бьорнса", "Читати ст. 84-90"),
                Lesson(10, 5, "12:40", "13:25", "Фізична культура", "Спортзал", "Клименко О. В.", "Легка атлетика: біг 100м"),
            ),
        ),
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 3),
            dayOfWeekName = "Середа",
            lessons = listOf(
                Lesson(11, 1, "08:30", "09:15", "Алгебра", "302", "Коваленко О. М.", "Формули скороченого множення", "№ 301, 305"),
                Lesson(12, 2, "09:25", "10:10", "Географія", "401", "Дорошенко П. К.", "Кліматичні пояси Землі", "Практична робота №4"),
                Lesson(13, 3, "10:30", "11:15", "Інформатика", "108", "Глушков В. М.", "Цикли в Python", "Написати програму №2"),
                Lesson(14, 4, "11:35", "12:20", "Українська література", "210", "Шевченко Т. Г.", "Поема «Заповіт»", "Вивчити напам'ять"),
            ),
        ),
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 4),
            dayOfWeekName = "Четвер",
            lessons = listOf(
                Lesson(15, 1, "08:30", "09:15", "Фізика", "104", "Бойко В. П.", "Лабораторна робота: вимірювання жорсткості пружини"),
                Lesson(16, 2, "09:25", "10:10", "Англійська мова", "312", "Smith J.", "Vocabulary: Environment"),
                Lesson(17, 3, "10:30", "11:15", "Всесвітня історія", "405", "Бондаренко І. С.", "Великі географічні відкриття"),
                Lesson(18, 4, "11:35", "12:20", "Мистецтво", "101", "Примаченко М. О.", "Орнаменти українського бароко"),
            ),
        ),
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 5),
            dayOfWeekName = "П'ятниця",
            lessons = listOf(
                Lesson(19, 1, "08:30", "09:15", "Геометрія", "302", "Коваленко О. М.", "Теорема про суму кутів трикутника"),
                Lesson(20, 2, "09:25", "10:10", "Українська мова", "210", "Шевченко Т. Г.", "Контрольний диктант"),
                Lesson(21, 3, "10:30", "11:15", "Основи здоров'я", "201", "Мельник Н. В.", "Безпека в побуті"),
                Lesson(22, 4, "11:35", "12:20", "Фізична культура", "Спортзал", "Клименко О. В.", "Волейбол: передача м'яча"),
            ),
        ),
        // Вихідні теж у тижні: смуга днів має бути повною, а «сьогодні» — знайденим.
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 6),
            dayOfWeekName = "Субота",
            lessons = emptyList(),
        ),
        DaySchedule(
            date = baseDate.minusDays(baseDate.dayOfWeek.value.toLong() - 7),
            dayOfWeekName = "Неділя",
            lessons = emptyList(),
        ),
    )

    val diaries: List<DisciplineDiary> = listOf(
        DisciplineDiary(
            id = 1,
            subject = "Алгебра",
            periodId = 1,
            teacher = "Коваленко О. М.",
            averageMark = "10,5",
            missedLessons = 0,
            presenceProgress = 1.0,
            presence = "100%",
            marks = listOf(
                MarkEntry("m1", "11", "Поточна", "Квадратичні функції", date = baseDate.minusDays(2)),
                MarkEntry("m2", "10", "Самостійна робота", "Самостійна робота №2", date = baseDate.minusDays(25)),
                MarkEntry("m3", "11", "Контрольна робота", "Тематична контрольна", date = baseDate.minusDays(40)),
                MarkEntry("m4", "10", "Поточна", "Квадратні рівняння"),
            ),
        ),
        DisciplineDiary(
            id = 2,
            subject = "Українська мова",
            periodId = 1,
            teacher = "Шевченко Т. Г.",
            averageMark = "11,0",
            missedLessons = 1,
            presenceProgress = 0.94,
            presence = "94%",
            marks = listOf(
                MarkEntry("m5", "12", "Тематична", "Твір-роздум", date = baseDate.minusDays(3)),
                MarkEntry("m6", "10", "Поточна", "Складні речення"),
                MarkEntry("m7", "11", "Контрольна", "Контрольний диктант"),
            ),
        ),
        DisciplineDiary(
            id = 3,
            subject = "Фізика",
            periodId = 1,
            teacher = "Бойко В. П.",
            averageMark = "9,0",
            missedLessons = 0,
            presenceProgress = 0.88,
            presence = "88%",
            marks = listOf(
                MarkEntry("m8", "9", "Поточна", "Закони Ньютона"),
                MarkEntry("m9", "8", "Самостійна", "Фізичний диктант"),
                MarkEntry("m10", "10", "Поточна", "Закон Гука"),
            ),
        ),
        DisciplineDiary(
            id = 4,
            subject = "Англійська мова",
            periodId = 1,
            teacher = "Smith J.",
            averageMark = "11,5",
            missedLessons = 0,
            presenceProgress = 1.0,
            presence = "100%",
            marks = listOf(
                MarkEntry("m11", "12", "Поточна", "Essay Writing"),
                MarkEntry("m12", "11", "Поточна", "Grammar Test"),
            ),
        ),
        DisciplineDiary(
            id = 5,
            subject = "Історія України",
            periodId = 1,
            teacher = "Бондаренко І. С.",
            averageMark = "10,0",
            missedLessons = 2,
            presenceProgress = 0.9,
            presence = "90%",
            marks = listOf(
                MarkEntry("m13", "10", "Поточна", "Козацькі повстання"),
                MarkEntry("m14", "10", "Тематична", "Тематичне оцінювання"),
            ),
        ),
        DisciplineDiary(
            id = 6,
            subject = "Геометрія",
            periodId = 2,
            teacher = "Коваленко О. М.",
            averageMark = "9,5",
            missedLessons = 0,
            presenceProgress = 1.0,
            presence = "100%",
            marks = listOf(
                MarkEntry("m15", "9", "Поточна", "Паралельні прямі"),
                MarkEntry("m16", "10", "Поточна", "Сума кутів трикутника"),
            ),
        ),
    )

    /** Семестри з датами — потрібні для фільтрів відвідуваності й табелів. */
    val periodRanges: List<PeriodRange> = listOf(
        PeriodRange(1, "I семестр", baseDate.minusDays(120), baseDate.minusDays(8)),
        PeriodRange(2, "II семестр", baseDate.minusDays(7), baseDate.plusDays(75)),
        PeriodRange(3, "Річна", baseDate.minusDays(120), baseDate.plusDays(75)),
    )

    /** Чати: список діалогів із непрочитаними. */
    val chatList: List<ChatSummary> = listOf(
        ChatSummary(
            id = 1,
            name = "Коваленко О. М.",
            lastMessage = "Не забудьте підписати щоденник до п’ятниці.",
            created = baseDate.atTime(9, 42),
            unreadCount = 2,
        ),
        ChatSummary(
            id = 2,
            name = "7-Б клас",
            lastMessage = "Добрий день! Сьогодні урок фізики відбудеться онлайн.",
            created = baseDate.atTime(8, 15),
            unreadCount = 0,
            isGroup = true,
            participants = 19,
        ),
        ChatSummary(
            id = 3,
            name = "Адміністрація",
            lastMessage = "У п’ятницю навчання закінчується о 12:00.",
            created = baseDate.minusDays(1).atTime(16, 5),
            unreadCount = 1,
        ),
    )

    /** Повідомлення діалогів. */
    val chatMessages: Map<Int, List<ChatMessage>> = mapOf(
        1 to listOf(
            ChatMessage(
                id = 101,
                author = "Коваленко О. М.",
                text = "Вітаю! Завтра контрольна з алгебри, будь ласка повторити параграф 14.",
                created = baseDate.atTime(9, 30),
            ),
            ChatMessage(
                id = 102,
                author = "Олена Мельник",
                text = "Дякую, вже повторила.",
                created = baseDate.atTime(9, 35),
                isReceived = false,
            ),
            ChatMessage(
                id = 103,
                author = "Коваленко О. М.",
                text = "Не забудьте підписати щоденник до п’ятниці.",
                created = baseDate.atTime(9, 42),
            ),
        ),
        2 to listOf(
            ChatMessage(
                id = 201,
                author = "Шевченко Т. Г.",
                text = "Добрий день! Сьогодні урок фізики відбудеться онлайн.",
                created = baseDate.atTime(8, 15),
            ),
            ChatMessage(
                id = 202,
                author = "Аліна Бондаренко",
                text = "А лінк буде?",
                created = baseDate.atTime(8, 20),
            ),
            ChatMessage(
                id = 203,
                author = "Шевченко Т. Г.",
                text = "Так, кину в класному чаті.",
                created = baseDate.atTime(8, 25),
                attachments = 1,
            ),
        ),
        3 to listOf(
            ChatMessage(
                id = 301,
                author = "Адміністрація",
                text = "У п’ятницю навчання закінчується о 12:00.",
                created = baseDate.minusDays(1).atTime(16, 5),
            ),
        ),
    )

    /** Події календаря: зустрічі, новини, дні народження. */
    val calendarEvents: List<CalendarEvent> = listOf(
        CalendarEvent(
            id = 1,
            name = "Батьківські зустрічі",
            date = baseDate.plusDays(3),
            time = "18:00",
            notes = "Зустріч батьків 7-х класів у кабінеті 302.",
            type = CalendarEventType.Meeting,
            meetingName = "Зустріч батьків",
        ),
        CalendarEvent(
            id = 2,
            name = "День народження Аліни Бондаренко",
            date = baseDate.plusDays(5),
            type = CalendarEventType.Birthday,
        ),
        CalendarEvent(
            id = 3,
            name = "Онлайн-зустріч із класним керівником",
            date = baseDate.plusDays(7),
            time = "16:30",
            type = CalendarEventType.OwnMeeting,
            hasVideoConference = true,
        ),
        CalendarEvent(
            id = 4,
            name = "Виставка учнівських робіт",
            date = baseDate.plusDays(12),
            notes = "Творчі роботи учнів 7-Б класу у вестибюлі.",
            type = CalendarEventType.News,
        ),
        CalendarEvent(
            id = 5,
            name = "Навчальна поїздка до музею",
            date = baseDate.plusDays(19),
            time = "08:00",
            type = CalendarEventType.Other,
        ),
    )

    /** Відвідуваність за останні три тижні: два пропуски, решта — присутні. */
    val attendance = AttendanceSnapshot(
        periods = periodRanges,
        days = buildAttendanceDays(),
    )

    /** Табелі, довідки й зауваження школи. */
    val reports = ReportsSnapshot(
        periods = periodRanges,
        reportTypes = listOf(
            ReportTypeOption(1, "Табель"),
            ReportTypeOption(2, "Довідка"),
            ReportTypeOption(3, "Зауваження"),
        ),
        reports = listOf(
            SchoolReport(
                id = 1,
                date = baseDate.minusDays(3),
                reportTypeId = 1,
                typeName = "Табель",
                additionalData = "II семестр",
                author = "Секретар школи",
                message = "Табель оцінок за I семестр підтверджено директором.",
                attachments = 1,
            ),
            SchoolReport(
                id = 2,
                date = baseDate.minusDays(2),
                reportTypeId = 3,
                typeName = "Зауваження",
                additionalData = "Українська мова",
                author = "Шевченко Т. Г.",
                message = "Прохання виправити роботу № 12 до наступного уроку.",
                severity = 1,
            ),
            SchoolReport(
                id = 3,
                date = baseDate.minusDays(20),
                reportTypeId = 2,
                typeName = "Довідка",
                additionalData = null,
                author = "Секретар школи",
                message = "Довідка про навчання учня 7-Б класу за період 01.09–30.11.",
                attachments = 2,
            ),
            SchoolReport(
                id = 4,
                date = baseDate.minusDays(40),
                reportTypeId = 1,
                typeName = "Табель",
                additionalData = "I семестр",
                author = "Секретар школи",
                message = "Проміжний табель за I семестр.",
            ),
        ),
    )

    val evaluations = EvaluationSnapshot(
        documents = listOf(
            EvaluationDocument(
                id = 1,
                name = "II семестр / " + baseDate.year.toString() + "/" + (baseDate.year + 1),
                kind = EvaluationKind.Timesheet,
                isSigned = true,
                date = baseDate.minusDays(3),
                columns = listOf(EvaluationColumn(0, "Оцінка")),
                rows = listOf(
                    EvaluationRow(1, "Алгебра", values = mapOf(0 to "11")),
                    EvaluationRow(2, "Українська мова", values = mapOf(0 to "10")),
                    EvaluationRow(3, "Фізика", values = mapOf(0 to "9")),
                ),
            ),
            EvaluationDocument(
                id = 2,
                name = "I семестр / " + baseDate.year.toString() + "/" + (baseDate.year + 1),
                kind = EvaluationKind.Timesheet,
                isSigned = true,
                date = baseDate.minusDays(90),
                columns = listOf(EvaluationColumn(0, "Оцінка")),
                rows = listOf(
                    EvaluationRow(1, "Алгебра", values = mapOf(0 to "10")),
                    EvaluationRow(2, "Українська мова", values = mapOf(0 to "11")),
                    EvaluationRow(3, "Фізика", values = mapOf(0 to "8")),
                ),
            ),
            EvaluationDocument(
                id = 3,
                name = "Навчальний рік " + (baseDate.year - 1).toString() + "/" + baseDate.year,
                kind = EvaluationKind.TimesheetYear,
                isSigned = true,
                date = baseDate.minusYears(1).minusDays(10),
                columns = listOf(EvaluationColumn(0, "Оцінка")),
                rows = listOf(
                    EvaluationRow(1, "Алгебра", values = mapOf(0 to "10")),
                    EvaluationRow(2, "Українська мова", values = mapOf(0 to "10")),
                ),
            ),
        ),
    )

    private fun buildAttendanceDays(): List<AttendanceDay> {
        val days = mutableListOf<AttendanceDay>()
        var day = baseDate
        while (days.size < 15) {
            if (day.dayOfWeek.value <= 5) {
                val absent = days.size == 3 || days.size == 9
                days += AttendanceDay(
                    date = day,
                    isPresent = !absent,
                    absenceType = if (absent) "Хвороба" else null,
                    comment = if (absent) "Лікарняний лист" else null,
                    attendanceTimes = if (absent) emptyList() else listOf("08:12", "08:15"),
                )
            }
            day = day.minusDays(1)
        }
        return days
    }

    val homeworks: List<HomeworkItem> = listOf(        HomeworkItem(
            id = "hw1",
            subject = "Алгебра",
            task = "Розв'язати вправи № 245, 247 на стор. 88. Підготуватися до самостійної.",
            dueDate = baseDate,
            isCompleted = false,
            teacher = "Коваленко О. М.",
        ),
        HomeworkItem(
            id = "hw2",
            subject = "Українська мова",
            task = "Параграф 14, виконати вправу 112 (письмово). Завдання 3 на вибір.",
            dueDate = baseDate,
            isCompleted = true,
            teacher = "Шевченко Т. Г.",
        ),
        HomeworkItem(
            id = "hw3",
            subject = "Фізика",
            task = "Читати §18, розв'язати задачу №3 зі збірника задач.",
            dueDate = baseDate.plusDays(1),
            isCompleted = false,
            teacher = "Бойко В. П.",
        ),
        HomeworkItem(
            id = "hw4",
            subject = "Англійська мова",
            task = "Student's Book: Ex. 4 p. 56. Вивчити нові слова з теми Environment.",
            dueDate = baseDate.plusDays(1),
            isCompleted = false,
            teacher = "Smith J.",
        ),
        HomeworkItem(
            id = "hw5",
            subject = "Українська література",
            task = "Вивчити напам'ять «Заповіт» Т.Г. Шевченка.",
            dueDate = baseDate.plusDays(2),
            isCompleted = false,
            teacher = "Шевченко Т. Г.",
        ),
    )
}

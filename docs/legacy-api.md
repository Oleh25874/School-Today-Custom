# Відновлений API School Today

Джерело: декомпільований `SchoolApp.dll` (ilspycmd) → `SchoolApp.RestService/*.cs`.

## Загальні відомості

| Параметр | Значення |
| --- | --- |
| Основний хост | `https://school-today.com` |
| Резервний хост | `https://school-today.azurewebsites.net` |
| Авторизація | forms-auth на cookie (`TokenCookie`), вхід через `https://school-today.com/api/Auth/{scheme}` |
| Формат | JSON, параметри GET — query string, POST — тіло або query |
| Виявлено викликів | 172 у 35 контролерах |

Cookie-авторизація означає, що новому клієнту достатньо тримати cookie після логіна й надсилати її з кожним запитом — окремих Bearer-токенів немає.

## App (3)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/App/GetAppData` | `SchoolDataModel` | new { appID, schoolID } |
| GET | `api/App/GetPublicInfo` | `PublicInfoModel` | new { appID, schoolID } |
| GET | `api/App/GetSchoolData` | `SchoolDataModel` | new { schoolID } |

## AppApi (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/AppApi/CurrentVersionNameA` | `string` | new { id = appId } |
| GET | `api/AppApi/CurrentVersionNameI` | `string` | new { id = appId } |

## Calendar (7)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Calendar/GetMeetingConfigurationPersons` | `MeetingConfigurationPersonData` | new { } |
| GET | `api/Calendar/GetPersonAvailableTimes` | `MeetingPersonAvailabilityData` | new { configurationID } |
| GET | `api/Calendar/GetPersonCalendarList` | `CalendarData` | new { } |
| POST | `api/Calendar/CreateMeeting` | `CalendarModel` | model |
| POST | `api/Calendar/DeleteMeeting` | `bool` | model |
| POST | `api/Calendar/UpdateMeeting` | `bool` | model |
| POST (query/params) | `api/Calendar/GetPupilCalendarList` | `CalendarData` | new { pupilID } |

## ChatMessage (15)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/ChatMessage/GetChatList` | `ChatListModel` | new { } |
| GET | `api/ChatMessage/GetChatsForAssignment` | `ChatsForAssignmentResult` | new { } |
| POST | `api/ChatMessage/AssignChats` | `bool` | assignments |
| POST | `api/ChatMessage/AssignChatsToFolder` | `bool` | model |
| POST | `api/ChatMessage/ChangeReaction` | `ChatMessageChangeReactionResultModel` | CS_0024_003C_003E8__locals4.model |
| POST | `api/ChatMessage/CreateChatGroup` | `ChatGroupModel` | model |
| POST | `api/ChatMessage/DeleteChatGroup` | `bool` | model |
| POST | `api/ChatMessage/DeleteChatMessage` | `bool` | model |
| POST | `api/ChatMessage/EditChatGroup` | `ChatGroupModel` | model |
| POST | `api/ChatMessage/SendChatMessage` | `int` | CS_0024_003C_003E8__locals7.model |
| POST | `api/ChatMessage/SendChatMessageFiles` | `int` | CS_0024_003C_003E8__locals7.model |
| POST | `api/ChatMessage/UpdateChatMessage` | `bool` | model |
| POST (query/params) | `api/ChatMessage/ChangeStatus` | `bool` | new { chatId, messageId } |
| POST (query/params) | `api/ChatMessage/MarkChatAsUnread` | `bool` | new { chatId } |
| POST (query/params) | `api/ChatMessage/PinMessage` | `PinChatMessageResultModel` | new { messageID = model.MessageID } |

## ClassCourse (4)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| POST (query/params) | `api/ClassCourse/CompleteClassCourseLesson` | `bool` | new { lessonID } |
| POST (query/params) | `api/ClassCourse/GetClassCourseLessonStatus` | `bool` | new { lessonID } |
| POST (query/params) | `api/ClassCourse/GetPupilClassCourse` | `PupilClassCourseData` | new { pupilID, classCourseID } |
| POST (query/params) | `api/ClassCourse/GetPupilClassCourseList` | `PupilClassCourseListData` | new { pupilID } |

## ClassMessage (8)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/ClassMessage/GetAdditionalClassMessages` | `ClassMessageData` | new { classID, lastTicks } |
| GET | `api/ClassMessage/GetClassMessages` | `ClassMessageData` | new { classID } |
| POST | `api/ClassMessage/ChangeReaction` | `ClassMessageChangeReactionResultModel` | CS_0024_003C_003E8__locals4.model |
| POST | `api/ClassMessage/CreateMessage` | `int` | CS_0024_003C_003E8__locals7.model |
| POST | `api/ClassMessage/DeleteMessage` | `bool` | model |
| POST | `api/ClassMessage/EditMessage` | `bool` | CS_0024_003C_003E8__locals4.model |
| POST | `api/ClassMessage/PublishMessage` | `bool` | model |
| POST (query/params) | `api/ClassMessage/ChangeStatus` | `bool` | new { classId, timestamp } |

## Course (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Course/GetParentCourseChapterList` | `ParentCourseChapterData` | new { courceID } |
| GET | `api/Course/GetParentCourseList` | `ParentCourseDataByClass` | new { grouped } |

## Diary (7)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Diary/GetDisciplineDiaryClassCourseLessonList` | `DiaryLessonMarkData` | new { disciplineID, id, schoolPeriodID } |
| GET | `api/Diary/GetDisciplineDiaryClassGroupLessonList` | `DiaryLessonMarkData` | new { disciplineID, id, startDate, endDate } |
| GET | `api/Diary/GetDisciplineDiaryClassLessonList` | `DiaryLessonMarkData` | new { disciplineID, id, startDate, endDate } |
| GET | `api/Diary/GetDisciplineDiaryList` | `DiaryData` | new { } |
| GET | `api/Diary/GetPupilProgress` | `PupilProgressData` | new { pupilID } |
| POST | `api/Diary/SaveClassDiaryListWithGroups` | `DiaryDisciplineClassSaveResponseModel` | data |
| POST (query/params) | `api/Diary/GetPupilMarkList` | `PupilMarkData` | new { pupilID } |

## General (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/General/GetAuthToken` | `AuthTokenModel` | new { } |
| POST (query/params) | `api/General/GetUserGeneralInfo` | `UserGeneralInfoModel` | new { fetchDayLimits } |

## Init (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| POST (query/params) | `api/Init/Initialize` | `bool` | new { culture = "uk" } |

## Library (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Library/GetSchoolBookList` | `SchoolBookData` | new { } |

## LibraryResourceInfo (9)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/LibraryResourceInfo/GetBorrowedLibrary` | `BorrowedLibraryResourceInfoData` | new { } |
| GET | `api/LibraryResourceInfo/GetLibrary` | `LibraryResourceInfoData` | new { } |
| GET | `api/LibraryResourceInfo/GetLibraryResourceInfo` | `LibraryResourceInfoExtendModel` | new { libraryResourceID } |
| GET | `api/LibraryResourceInfo/GetLibraryUsers` | `LibraryUsersResult` | new { } |
| GET | `api/LibraryResourceInfo/GetMyLibrary` | `MyLibraryResourceInfoData` | new { } |
| GET | `api/LibraryResourceInfo/ScanBook` | `ScanBookResult` | new { qrCodeText } |
| POST (query/params) | `api/LibraryResourceInfo/ConfirmLibraryResource` | `ResultModel` | new { id } |
| POST (query/params) | `api/LibraryResourceInfo/ReturnLibraryResource` | `ResultModel` | new { id, userID } |
| POST (query/params) | `api/LibraryResourceInfo/TakeLibraryResource` | `ResultModel` | new { id, userID } |

## Meal (6)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Meal/GetMealCatalog` | `MealCatalogData` | new { } |
| GET | `api/Meal/GetMenuMonthStatistics` | `MenuPupilMonthStatisticsModel` | new { pupilID, selectedMonthID } |
| GET | `api/Meal/GetMenuPosterPupil` | `MenuPosterPupilModel` | new { pupilId = pupilId, dateString = date.ToString("MM/dd/yyyy", (IFormatProvider)CultureInfo.InvariantCulture) } |
| GET | `api/Meal/GetMenuStatistics` | `MenuPupilStatisticsModel` | new { pupilID } |
| POST | `api/Meal/SaveMenuPupilEdit` | `bool` | data |
| POST (query/params) | `api/Meal/GetMenuPupilForEdit` | `MenuPupilSelectedModel` | new { pupilId = pupilId, dateString = date.ToString("MM/dd/yyyy", (IFormatProvider)CultureInfo.InvariantCulture), getLim |

## Menu (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Menu/GetMenuClassOverviewByDay` | `MenuClassOverviewModel` | new { classId = classId, dateString = date.ToString("MM/dd/yyyy", (IFormatProvider)CultureInfo.InvariantCulture) } |

## News (4)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| POST | `api/News/AddClassNewsV2` | `NewsSendResponseModel` | model |
| POST (query/params) | `api/News/AddReaction` | `bool` | new { newsId = newsId, reaction = ((NewsReaction)(ref reaction)/*cast due to .constrained prefix*/).GetHashCode() } |
| POST (query/params) | `api/News/ChangeStatus` | `bool` | new { newsId } |
| POST (query/params) | `api/News/MarkAllAsSeen` | `bool` | new { } |

## Parent (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Parent/GetParentNotifications` | `ParentNotificationModel` | new { } |

## Poll (7)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| POST | `api/Poll/SavePoll` | `bool` | saveModel |
| POST | `api/Poll/SavePollPupil` | `bool` | saveModel |
| POST | `api/Poll/SavePollTeacher` | `bool` | saveModel |
| POST (query/params) | `api/Poll/ChangeStatus` | `bool` | new { pollId } |
| POST (query/params) | `api/Poll/GetPollList` | `PollData` | new { pupilID } |
| POST (query/params) | `api/Poll/GetPollPupilList` | `PollData` | new { pupilID } |
| POST (query/params) | `api/Poll/GetPollTeacherList` | `PollData` | new { } |

## Pupil (3)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Pupil/GetLessonAvailablePupils` | `WorkshopAvailablePupilModel` | new { timetableId } |
| GET | `api/Pupil/GetWorkshopAvailablePupils` | `WorkshopAvailablePupilModel` | new { workshopTimetableID } |
| POST (query/params) | `api/Pupil/Get` | `PupilModel` | new { id } |

## PupilDaybook (6)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/PupilDaybook/GetTeacherRating` | `TeacherRatingData` | new { lessonID, ratingType } |
| POST | `api/PupilDaybook/GetPupilLessonTask` | `PupilLessonTaskData` | data |
| POST | `api/PupilDaybook/SaveTeacherRating` | `bool` | model |
| POST (query/params) | `api/PupilDaybook/GetPupilDaybook` | `PupilDaybookData` | new { pupilID = pupilID, dateString = date.ToString("MM/dd/yyyy", (IFormatProvider)CultureInfo.InvariantCulture) } |
| POST (query/params) | `api/PupilDaybook/GetPupilTest` | `PupilTestData` | new { pupilID } |
| POST (query/params) | `api/PupilDaybook/GetTeacherTest` | `TeacherTestData` | new { } |

## PupilPayment (4)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/PupilPayment/GetPupilPaymentBalance` | `PupilPaymentBalanceData` | new { } |
| POST | `api/PupilPayment/AddPupilPaymentComment` | `bool` | model |
| POST (query/params) | `api/PupilPayment/AllPaymentReviewed` | `PupilPaymentReviewStatusModel` | new { pupilID } |
| POST (query/params) | `api/PupilPayment/GetPupilPaymentList` | `PupilPaymentData` | new { pupilID } |

## PupilPayment2 (4)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/PupilPayment2/GetPupilPaymentBalance` | `PupilPayment2BalanceData` | new { } |
| POST | `api/PupilPayment2/AddPupilPaymentOutcomeComment` | `bool` | model |
| POST (query/params) | `api/PupilPayment2/GetPupilPaymentList` | `PupilPayment2Data` | new { pupilID } |
| POST (query/params) | `api/PupilPayment2/PaymentBalanceReviewed` | `PupilPaymentReviewStatusModel` | new { balanceID, pupilID } |

## PupilPoint (3)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| DELETE | `api/PupilPoint/DeletePupilPoint` | `bool` | new { pupilPointID } |
| GET | `api/PupilPoint/GetPupilPointList` | `PupilPointData` | new { pupilID } |
| POST | `api/PupilPoint/SavePupilPoint` | `int` | model |

## PupilPresence2 (3)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/PupilPresence2/GetPupilPresence` | `PupilPresenceData` | new { classID = classID, dateString = date.ToString("MM/dd/yyyy", (IFormatProvider)CultureInfo.InvariantCulture) } |
| GET | `api/PupilPresence2/GetPupilPresenceView` | `PupilPresenceViewData` | new { pupilID } |
| POST | `api/PupilPresence2/SavePupilPresence` | `bool` | model |

## PupilReport (11)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/PupilReport/EditPupilReport` | `PupilReportEditModel` | new { pupilID, pupilReportID } |
| GET | `api/PupilReport/GetClassCharacteristics` | `ClassCharacteristicsData` | new { classID } |
| GET | `api/PupilReport/GetProgressCertificate` | `ProgressCertificateData` | new { certificateId } |
| POST | `api/PupilReport/SaveCertificatePupilComments` | `bool` | model |
| POST | `api/PupilReport/SavePupilReport` | `int` | model |
| POST | `api/PupilReport/SignEducationalReport` | `bool` | signModel |
| POST | `api/PupilReport/SignEvaluationReport` | `bool` | signModel |
| POST | `api/PupilReport/SignEvaluationYearReport` | `bool` | signModel |
| POST | `api/PupilReport/SignTimesheetReport` | `bool` | signModel |
| POST (query/params) | `api/PupilReport/GetPupilEvaluationList` | `PupilEvaluationData` | new { pupilID } |
| POST (query/params) | `api/PupilReport/GetPupilReportList` | `PupilReportData` | new { pupilID } |

## Scan (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Scan/VerifyQRCode` | `QRCodeResult` | new { qrCodeText } |

## SchoolService (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/SchoolService/GetSchoolServicesList` | `SchoolServiceData` | new { pupilID } |
| POST | `api/SchoolService/SaveOrderOptions` | `bool` | saveModel |

## Security (5)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| POST | `api/Security/ForgotPassword` | `ForgotPasswordResultModel` | model |
| POST | `api/Security/UpdatePushToken` | `bool` | data |
| POST | `api/Security/VerifyUser` | `VerifyUserResultModel` | model |
| POST (query/params) | `api/Security/DeactivateUser` | `bool` | new { } |
| POST (query/params) | `api/Security/SignOutOS` | `bool` | new { deviceId } |

## Shop (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Shop/GetShopStatus` | `ShopStatusModel` | new { pupilID } |
| POST | `api/Shop/Buy` | `ShopBuyResult` | — |

## Teacher (1)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Teacher/GetProfileByUser` | `TeacherProfileModel` | new { } |

## Timetable (2)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Timetable/GetTeacherHomeworks` | `TeacherHomeworkModel` | new { teacherID } |
| POST | `api/Timetable/SaveTeacherHomework` | `bool` | model |

## TimetableItem (8)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/TimetableItem/GetTimetableItem` | `TimetableItemViewModel` | new { timetableID, pupilID, type } |
| POST | `api/TimetableItem/AddPupilToLesson` | `bool` | model |
| POST | `api/TimetableItem/AddPupilToWorkshop` | `bool` | model |
| POST | `api/TimetableItem/SaveTimetableCourseHomework` | `bool` | model |
| POST | `api/TimetableItem/SaveTimetableHomework` | `bool` | model |
| POST | `api/TimetableItem/SaveTimetableItem` | `bool` | model |
| POST | `api/TimetableItem/SaveWorkshopTimetableHomework` | `bool` | model |
| POST (query/params) | `api/TimetableItem/EditTimetableItem` | `TimetableItemEditModel` | new { timetableID = timetableID, type = type, supportsWorkshopDiary = true } |

## User (5)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/User/ConnectUser` | `ResultModel` | new { code } |
| GET | `api/User/GetConnectUsers` | `ConnectUsersModel` | new { } |
| GET | `api/User/GetUserLoyaltyPoints` | `UserLoyaltyModel` | new { } |
| POST | `api/User/UpdateUser` | `bool` | model |
| POST | `api/User/UpdateUserPhoto` | `bool` | model |

## UserMessage (11)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/UserMessage/GetMessageGroupDataV3` | `MessageGroupListModel` | new { includeMessageGroupFilter } |
| POST | `api/UserMessage/ChangeReaction` | `MessageChangeReactionResultModel` | CS_0024_003C_003E8__locals4.model |
| POST | `api/UserMessage/DeleteGroupMessage` | `bool` | model |
| POST | `api/UserMessage/SendAnonymousMessage` | `SendAnonymousMessageResultModel` | model |
| POST | `api/UserMessage/SendMessage` | `int` | CS_0024_003C_003E8__locals7.model |
| POST | `api/UserMessage/SendMessageFiles` | `int` | CS_0024_003C_003E8__locals7.model |
| POST | `api/UserMessage/SendNotification` | `bool` | model |
| POST | `api/UserMessage/SendParentNotificationCallApproval` | `bool` | model |
| POST | `api/UserMessage/TrackAnonymousMessage` | `TrackAnonymousMessageResultModel` | model |
| POST | `api/UserMessage/UpdateGroupMessage` | `bool` | model |
| POST (query/params) | `api/UserMessage/ChangeStatus` | `bool` | new { messageGroupFromId, messageGroupToId } |

## UserTask (15)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/UserTask/GetTags` | `TaskTagListModel` | new { } |
| GET | `api/UserTask/GetUserTaskList` | `UserTaskListModel` | new { userID } |
| GET | `api/UserTask/GetUserTaskPersonList` | `UserTaskPersonListModel` | new { } |
| GET | `api/UserTask/v2/GetUserTaskDetail` | `UserTaskDetailModel` | new { id = userTaskID } |
| GET | `api/UserTask/v2/GetUserTaskList` | `UserTaskV2ListModel` | new { userID } |
| POST | `api/UserTask/AddComment` | `bool` | model |
| POST | `api/UserTask/ChangeStatus` | `bool` | model |
| POST | `api/UserTask/DeleteComment` | `UserTaskMutationResultModel` | model |
| POST | `api/UserTask/EditComment` | `UserTaskMutationResultModel` | model |
| POST | `api/UserTask/v2/AddComment` | `UserTaskCommentModel` | model |
| POST | `api/UserTask/v2/ChangeStatus` | `UserTaskMutationResultModel` | model |
| POST | `api/UserTask/v2/Create` | `UserTaskMutationResultModel` | model |
| POST | `api/UserTask/v2/Edit` | `UserTaskMutationResultModel` | model |
| POST | `api/UserTask/v2/ParseAi` | `UserTaskAiParseResultModel` | model |
| POST | `api/UserTask/v2/Redirect` | `UserTaskMutationResultModel` | model |

## Workshop (6)

| Метод | Шлях | Відповідь | Параметри |
| --- | --- | --- | --- |
| GET | `api/Workshop/GetWorkshopClasses` | `WorkshopClassData` | new { classID, startDateString, endDateString } |
| GET | `api/Workshop/GetWorkshopInfo` | `WorkshopInfoModel` | new { workshopTimetableID } |
| POST | `api/Workshop/SaveWorkshopMembershipSelection` | `ResultModel` | saveData |
| POST | `api/Workshop/SaveWorkshopSelectList` | `bool` | saveData |
| POST | `api/Workshop/SaveWorkshopSelection` | `WorkshopSelectSaveResult` | saveData |
| POST (query/params) | `api/Workshop/GetWorkshopSelectList` | `WorkshopSelectData` | new { pupilID } |


package com.energyeffect.data.repository

import com.energyeffect.data.remote.EnergyApi
import com.energyeffect.shared.dto.AdminQuestionDto
import com.energyeffect.shared.dto.ImportResultDto
import com.energyeffect.shared.dto.TeacherReportDto
import com.energyeffect.shared.dto.TopicDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepository @Inject constructor(
    private val api: EnergyApi,
) {

    suspend fun students() = api.students()

    suspend fun topics(): List<TopicDto> = api.adminTopics()

    suspend fun questions(limit: Int = 50, offset: Int = 0): List<AdminQuestionDto> =
        api.adminQuestions(limit, offset)

    suspend fun deleteTopic(id: Int) = api.deleteTopic(id)

    suspend fun deleteQuestion(id: Int) = api.deleteQuestion(id)

    suspend fun appliances() = api.adminAppliances()

    suspend fun deleteAppliance(id: Int) = api.deleteAppliance(id)

    suspend fun importQuestions(json: String): ImportResultDto = api.importQuestions(json)

    suspend fun teacherReport(): TeacherReportDto = api.teacherReport()

    suspend fun importAppliancesCsv(csv: String): ImportResultDto = api.importAppliancesCsv(csv)
}

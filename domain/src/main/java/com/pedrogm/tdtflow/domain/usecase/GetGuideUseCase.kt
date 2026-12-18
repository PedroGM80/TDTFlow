package com.pedrogm.tdtflow.domain.usecase

import com.pedrogm.tdtflow.domain.model.Channel
import com.pedrogm.tdtflow.domain.model.GuideEntry
import com.pedrogm.tdtflow.domain.model.buildGuide
import com.pedrogm.tdtflow.domain.repository.EpgRepository
import javax.inject.Inject

/** Guía de programación de todos los canales: lo que emiten ahora y lo siguiente. */
class GetGuideUseCase @Inject constructor(
    private val repository: EpgRepository
) {
    suspend operator fun invoke(channels: List<Channel>, nowMs: Long): List<GuideEntry> =
        buildGuide(channels, repository.getAllSchedules(), nowMs)
}

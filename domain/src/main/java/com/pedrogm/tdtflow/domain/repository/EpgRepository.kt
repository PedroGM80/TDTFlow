package com.pedrogm.tdtflow.domain.repository

import com.pedrogm.tdtflow.domain.model.Program
import kotlinx.coroutines.flow.Flow

interface EpgRepository {
    fun getNowPlaying(epgId: String): Flow<Program?>
    fun getSchedule(epgId: String): Flow<List<Program>>

    /** Programación del día de todos los canales con guía (epgId -> programas por hora). */
    suspend fun getAllSchedules(): Map<String, List<Program>> = emptyMap()
}

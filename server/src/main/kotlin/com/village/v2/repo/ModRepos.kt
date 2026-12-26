package com.village.v2.repo

import com.village.v2.model.ModAction
import com.village.v2.model.ModBan
import com.village.v2.model.PassReset
import org.springframework.data.jpa.repository.JpaRepository

interface ModBanRepository : JpaRepository<ModBan, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<ModBan>
    fun findByMemberIdAndActive(memberId: Long, active: Int): List<ModBan>
    fun findByActive(active: Int): List<ModBan>
}

interface ModActionRepository : JpaRepository<ModAction, Long> {
    fun findTop100ByVillageIdOrderByIdDesc(villageId: Long): List<ModAction>
}

interface PassResetRepository : JpaRepository<PassReset, Long> {
    fun findByStateOrderByIdDesc(state: String): List<PassReset>
    fun findFirstByTargetAdminIdAndState(targetAdminId: Long, state: String): PassReset?
}

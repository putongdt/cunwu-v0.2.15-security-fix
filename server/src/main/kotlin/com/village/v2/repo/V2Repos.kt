package com.village.v2.repo

import com.village.v2.model.*
import org.springframework.data.jpa.repository.JpaRepository

interface UnitNodeRepository : JpaRepository<UnitNode, Long> {
    fun findByVillageIdOrderBySortAscIdAsc(villageId: Long): List<UnitNode>
    fun findByParentIdOrderBySortAscIdAsc(parentId: Long): List<UnitNode>
    fun countByParentId(parentId: Long): Long
}

interface MemberUnitRepository : JpaRepository<MemberUnit, Long> {
    fun findByUnitIdAndActiveOrderByIdAsc(unitId: Long, active: Int): List<MemberUnit>
    fun findByMemberIdAndActive(memberId: Long, active: Int): List<MemberUnit>
    fun findByMemberIdAndUnitIdAndActive(memberId: Long, unitId: Long, active: Int): MemberUnit?
    fun countByUnitIdAndActive(unitId: Long, active: Int): Long
    fun findByPostAndActive(post: String, active: Int): List<MemberUnit>
}

interface PostCatalogRepository : JpaRepository<PostCatalog, Long> {
    fun findAllByOrderBySortAscIdAsc(): List<PostCatalog>
    fun findByName(name: String): PostCatalog?
    fun existsByName(name: String): Boolean
}

interface RolePermRepository : JpaRepository<RolePerm, Long> {
    fun findByPost(post: String): List<RolePerm>
    fun findByPostAndPerm(post: String, perm: String): RolePerm?
    fun findAllByOrderByPostAsc(): List<RolePerm>
}

interface MemberPermRepository : JpaRepository<MemberPerm, Long> {
    fun findByMemberId(memberId: Long): List<MemberPerm>
    fun findByMemberIdAndPerm(memberId: Long, perm: String): MemberPerm?
}

interface FeedItemRepository : JpaRepository<FeedItem, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<FeedItem>
    fun findByVillageIdAndCategoryOrderByIdDesc(villageId: Long, category: String): List<FeedItem>
}

interface FeedOptionRepository : JpaRepository<FeedOption, Long> {
    fun findByFeedIdOrderBySortAscIdAsc(feedId: Long): List<FeedOption>
}

interface FeedVoteRepository : JpaRepository<FeedVote, Long> {
    fun findByFeedId(feedId: Long): List<FeedVote>
    fun findByFeedIdAndMemberId(feedId: Long, memberId: Long): FeedVote?
    fun countByFeedIdAndOptionId(feedId: Long, optionId: Long): Long
}

interface FeedOpinionRepository : JpaRepository<FeedOpinion, Long> {
    fun findByFeedIdOrderByIdAsc(feedId: Long): List<FeedOpinion>
}

interface AlertRepository : JpaRepository<Alert, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<Alert>
    fun findByVillageIdAndActiveOrderByIdDesc(villageId: Long, active: Int): List<Alert>
}

interface IdeaRepository : JpaRepository<Idea, Long> {
    fun findByVillageIdAndDeletedOrderByIdDesc(villageId: Long, deleted: Int): List<Idea>
}

interface IdeaCommentRepository : JpaRepository<IdeaComment, Long> {
    fun findByIdeaIdAndDeletedOrderByIdAsc(ideaId: Long, deleted: Int): List<IdeaComment>
    fun countByIdeaIdAndDeleted(ideaId: Long, deleted: Int): Long
}

interface DelRequestRepository : JpaRepository<DelRequest, Long> {
    fun findByStatusOrderByIdDesc(status: String): List<DelRequest>
    fun findByTargetTypeAndTargetIdAndStatus(targetType: String, targetId: Long, status: String): DelRequest?
}

interface DelBallotRepository : JpaRepository<DelBallot, Long> {
    fun findByRequestId(requestId: Long): List<DelBallot>
    fun findByRequestIdAndMemberId(requestId: Long, memberId: Long): DelBallot?
}

interface EditRequestRepository : JpaRepository<EditRequest, Long> {
    fun findByStatusOrderByIdAsc(status: String): List<EditRequest>
    fun findByMemberIdOrderByIdDesc(memberId: Long): List<EditRequest>
    fun findByMemberIdAndFieldAndStatus(memberId: Long, field: String, status: String): EditRequest?
}

interface SealRequestRepository : JpaRepository<SealRequest, Long> {
    fun findByStatusOrderByIdDesc(status: String): List<SealRequest>
}

interface ChatSessionRepository : JpaRepository<ChatSession, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<ChatSession>
    fun findByChannelId(channelId: Long): ChatSession?
}

interface SessionMemberRepository : JpaRepository<SessionMember, Long> {
    fun findBySessionId(sessionId: Long): List<SessionMember>
    fun findByMemberIdAndState(memberId: Long, state: String): List<SessionMember>
    fun findBySessionIdAndMemberId(sessionId: Long, memberId: Long): SessionMember?
    fun findBySessionIdAndState(sessionId: Long, state: String): List<SessionMember>
}

interface LedgerRepository : JpaRepository<Ledger, Long> {
    fun findByVillageIdAndPublishedOrderByIdDesc(villageId: Long, published: Int): List<Ledger>
}

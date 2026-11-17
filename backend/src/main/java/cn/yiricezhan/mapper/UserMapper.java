package cn.yiricezhan.mapper;

import cn.yiricezhan.entity.UserEntity;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface UserMapper extends BaseMapper<UserEntity> {
    @org.apache.ibatis.annotations.Insert("""
        INSERT INTO user_permission_audit(target_user_id,actor_id,before_role,before_enabled,
          after_role,after_enabled,reason) VALUES(#{targetUserId},#{actorId},#{beforeRole},
          #{beforeEnabled},#{afterRole},#{afterEnabled},#{reason})
        """)
    int insertAudit(cn.yiricezhan.entity.UserPermissionAudit audit);

    @Select("""
        SELECT CAST(a.id AS CHAR) AS id,CAST(a.target_user_id AS CHAR) AS targetUserId,
          CAST(a.actor_id AS CHAR) AS actorId,u.display_name AS actorName,
          a.before_role,a.before_enabled,a.after_role,a.after_enabled,a.reason,a.occurred_at
        FROM user_permission_audit a JOIN sys_user u ON u.id=a.actor_id
        WHERE a.target_user_id=#{id} ORDER BY a.id DESC LIMIT #{size} OFFSET #{offset}
        """)
    List<cn.yiricezhan.vo.UserAuditView> audits(@Param("id") long id,
        @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM user_permission_audit WHERE target_user_id=#{id}")
    long auditCount(long id);
    @Select("SELECT * FROM sys_user WHERE enabled = 1 AND role = 'ADMIN' ORDER BY id FOR UPDATE")
    List<UserEntity> lockAdmins();

    @Select("SELECT * FROM sys_user WHERE id = #{id} FOR UPDATE")
    UserEntity lockById(long id);

    // 展览结束不代表借展已结清；未归还、未结异常仍属于策展和工作人员的责任。
    @Select(
            """
            SELECT
                (SELECT COUNT(*) FROM loan_order
                 WHERE provider_id = #{id} AND status NOT IN ('RETURNED', 'REJECTED', 'CANCELLED'))
              + (SELECT COUNT(*) FROM exhibition e
                 WHERE curator_id = #{id} AND (
                     e.status NOT IN ('ENDED', 'CANCELLED')
                     OR EXISTS (SELECT 1 FROM loan_order l WHERE l.exhibition_id = e.id
                                AND l.status NOT IN ('RETURNED', 'REJECTED', 'CANCELLED'))
                     OR EXISTS (SELECT 1 FROM incident i JOIN loan_order l ON l.id = i.loan_id
                                WHERE l.exhibition_id = e.id AND i.status <> 'CLOSED')))
              + (SELECT COUNT(*) FROM exhibit
                 WHERE custodian_user_id = #{id} AND current_loan_id IS NOT NULL)
              + (SELECT COUNT(*) FROM incident WHERE assigned_to = #{id} AND status <> 'CLOSED')
              + (SELECT COUNT(*) FROM exhibition_member m JOIN exhibition e ON e.id = m.exhibition_id
                 WHERE m.user_id = #{id} AND m.enabled = 1 AND (
                     e.status NOT IN ('ENDED', 'CANCELLED')
                     OR EXISTS (SELECT 1 FROM loan_order l WHERE l.exhibition_id = e.id
                                AND l.status NOT IN ('RETURNED', 'REJECTED', 'CANCELLED'))
                     OR EXISTS (SELECT 1 FROM incident i JOIN loan_order l ON l.id = i.loan_id
                                WHERE l.exhibition_id = e.id AND i.status <> 'CLOSED')))
            """)
    long responsibilityCount(long id);

    @Update(
            """
            UPDATE sys_user SET role = #{role}, enabled = #{enabled}, version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int guardedUpdate(
            @Param("id") long id,
            @Param("role") String role,
            @Param("enabled") int enabled,
            @Param("version") int version);
}

package cn.yiricezhan.mapper;

import cn.yiricezhan.entity.AssistantDraft;
import cn.yiricezhan.vo.AssistantViews.Source;

import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AssistantMapper {
    @Select(
            """
SELECT l.id loan_id,a.id artwork_id,a.title,a.author_name,a.description,
a.source_url,a.source_credit,a.version artwork_version,l.status loan_status,l.is_installed installed,
EXISTS(SELECT 1 FROM layout_assignment la WHERE la.loan_id=l.id AND la.released_at IS NULL) assigned
FROM loan_order l JOIN exhibit e ON e.id=l.exhibit_id JOIN artwork a ON a.id=e.artwork_id
WHERE l.exhibition_id=#{show} AND l.status IN ('APPROVED','RECEIVED','INSTALLED','ON_DISPLAY')
ORDER BY l.id
""")
    List<Source> sources(long show);

    @Select("SELECT id FROM sys_user WHERE id=#{id} FOR UPDATE")
    Long lockUser(long id);

    @Select("SELECT * FROM assistant_draft WHERE creator_id=#{user} AND request_key=#{key}")
    AssistantDraft byKey(@Param("user") long user, @Param("key") String key);

    @Select("SELECT * FROM assistant_draft WHERE id=#{id} AND creator_id=#{user}")
    AssistantDraft owned(@Param("id") long id, @Param("user") long user);

    @Select("SELECT * FROM assistant_draft WHERE id=#{id} AND creator_id=#{user} FOR UPDATE")
    AssistantDraft lock(@Param("id") long id, @Param("user") long user);

    @Select(
            "SELECT COUNT(*) FROM assistant_draft WHERE creator_id=#{user} AND"
                + " created_at>=DATE_SUB(NOW(),INTERVAL 1 DAY)")
    int daily(long user);

    @Select("SELECT COUNT(*) FROM assistant_draft WHERE creator_id=#{user} AND status='GENERATING'")
    int running(long user);

    @Update(
            "UPDATE assistant_draft SET status='FAILED',error_code='AI_TIMEOUT' WHERE"
                + " creator_id=#{user} AND status='GENERATING' AND"
                + " created_at<DATE_SUB(NOW(),INTERVAL 2 MINUTE)")
    void expire(long user);

    @Insert(
            """
INSERT INTO assistant_draft(creator_id,exhibition_id,kind,request_key,instruction,context_json,model,status)
VALUES(#{user},#{show},#{kind},#{key},#{instruction},#{context},#{model},'GENERATING')
""")
    void insert(
            @Param("user") long user,
            @Param("show") long show,
            @Param("kind") String kind,
            @Param("key") String key,
            @Param("instruction") String instruction,
            @Param("context") String context,
            @Param("model") String model);

    @Update(
            "UPDATE assistant_draft SET content_json=#{content},status='GENERATED' WHERE id=#{id}"
                + " AND status='GENERATING'")
    int generated(@Param("id") long id, @Param("content") String content);

    @Update(
            "UPDATE assistant_draft SET status='FAILED',error_code=#{code} WHERE id=#{id} AND"
                + " status='GENERATING'")
    void failed(@Param("id") long id, @Param("code") String code);

    @Update(
            "UPDATE assistant_draft SET accepted_json=#{content},status='ACCEPTED' WHERE id=#{id}"
                + " AND status='GENERATED'")
    int accept(@Param("id") long id, @Param("content") String content);

    @Update(
            "UPDATE exhibition SET title=#{title},introduction=#{body},version=version+1 WHERE"
                + " id=#{id} AND version=#{version}")
    int updateIntroduction(
            @Param("id") long id,
            @Param("version") int version,
            @Param("title") String title,
            @Param("body") String body);

    @Select(
            "SELECT * FROM assistant_draft WHERE creator_id=#{user} AND exhibition_id=#{show} ORDER"
                + " BY id DESC LIMIT #{size} OFFSET #{offset}")
    List<AssistantDraft> history(
            @Param("user") long user,
            @Param("show") long show,
            @Param("offset") long offset,
            @Param("size") int size);

    @Select(
            "SELECT COUNT(*) FROM assistant_draft WHERE creator_id=#{user} AND"
                + " exhibition_id=#{show}")
    long count(@Param("user") long user, @Param("show") long show);
}

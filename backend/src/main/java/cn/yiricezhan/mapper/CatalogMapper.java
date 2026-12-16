package cn.yiricezhan.mapper;

import org.apache.ibatis.annotations.Select;

import java.util.*;

public interface CatalogMapper {
    @Select("SELECT 1")
    Integer ping();

    List<Map<String, Object>> publicExhibitions(Map<String, Object> q);

    List<Map<String, Object>> searchPublic(Map<String, Object> q);

    long countPublicExhibitions(Map<String, Object> q);

    Map<String, Object> publicExhibition(Map<String, Object> q);

    List<Map<String, Object>> publicArtworks(Map<String, Object> q);

    Map<String, Object> publicFile(Map<String, Object> q);

    Map<String, Object> privateFile(Map<String, Object> q);

    List<Map<String, Object>> exhibitions(Map<String, Object> q);

    long countExhibitions(Map<String, Object> q);

    List<Map<String, Object>> loans(Map<String, Object> q);

    long countLoans(Map<String, Object> q);

    Map<String, Object> loan(Map<String, Object> q);

    List<Map<String, Object>> loanStates(Map<String, Object> q);

    Map<String, Object> operations(Map<String, Object> q);
}

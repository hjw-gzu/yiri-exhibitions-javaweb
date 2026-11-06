package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import cn.yiricezhan.security.Role;

import net.sf.jsqlparser.parser.CCJSqlParserUtil;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Map;

class MapperSyntaxTest {
    @Test
    void privateFileAuthorizationSqlParsesForEveryRole() throws Exception {
        // 展开真实 Mapper 的四个动态权限分支，避免只验证 XML 格式而漏掉 SQL 括号错误。
        var config = new Configuration();
        try (var input = getClass().getResourceAsStream("/mapper/CatalogMapper.xml")) {
            assertNotNull(input);
            new XMLMapperBuilder(
                            input, config, "mapper/CatalogMapper.xml", config.getSqlFragments())
                    .parse();
        }
        var statement = config.getMappedStatement("cn.yiricezhan.mapper.CatalogMapper.privateFile");
        for (var role : Role.values()) {
            String sql =
                    statement
                            .getBoundSql(Map.of("id", 1L, "userId", 1L, "role", role.name()))
                            .getSql();
            assertNotNull(CCJSqlParserUtil.parse(sql), role.name());
        }
    }
}

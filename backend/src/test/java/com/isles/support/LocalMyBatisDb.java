package com.isles.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSessionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

/**
 * 测试用本地隔离库：H2 内存库（MySQL 兼容模式）+ MyBatis-Plus + Spring 事务。
 * 不连接任何运行中的 MySQL，也不读取项目配置或真实数据。
 */
public final class LocalMyBatisDb implements AutoCloseable {

    private final JdbcDataSource dataSource;
    private final SqlSessionTemplate session;
    public final TransactionTemplate transactions;

    public LocalMyBatisDb(String prefix, List<String> ddl, Class<?>... mapperTypes) {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + prefix + "_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
        dataSource.setUser("sa");
        dataSource.setPassword("");
        for (String statement : ddl) {
            execute(statement);
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.setEnvironment(new Environment("test", new SpringManagedTransactionFactory(), dataSource));
        for (Class<?> mapper : mapperTypes) {
            configuration.addMapper(mapper);
        }
        SqlSessionFactory factory = new MybatisSqlSessionFactoryBuilder().build(configuration);
        session = new SqlSessionTemplate(factory);
        transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    public void execute(String sql) {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (Exception ex) {
            throw new IllegalStateException("执行测试库 SQL 失败：" + sql, ex);
        }
    }

    public <T> T mapper(Class<T> type) {
        return session.getMapper(type);
    }

    @Override
    public void close() {
        execute("DROP ALL OBJECTS");
    }
}

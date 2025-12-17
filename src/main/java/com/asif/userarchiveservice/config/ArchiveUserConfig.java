package com.asif.userarchiveservice.config;

import com.atomikos.icatch.jta.UserTransactionImp;
import com.atomikos.icatch.jta.UserTransactionManager;
import com.atomikos.jdbc.AtomikosDataSourceBean;
import com.ibm.db2.jcc.DB2XADataSource;
import jakarta.transaction.UserTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import oracle.jdbc.xa.client.OracleXADataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.transaction.jta.JtaTransactionManager;

import javax.sql.DataSource;
import javax.sql.XADataSource;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Properties;

@Slf4j
@Configuration
@RequiredArgsConstructor
@Profile({"dev", "test"})
public class ArchiveUserConfig {

    private final Environment env;

    @Bean(name = "atomikosUserTransaction")
    public UserTransaction atomikosUserTransaction() {
        return new UserTransactionImp();
    }

    @Bean(name = "atomikosUserTransactionManager", initMethod = "init", destroyMethod = "close")
    public UserTransactionManager atomikosUserTransactionManager() {
        UserTransactionManager utm = new UserTransactionManager();
        utm.setForceShutdown(false);
        return utm;
    }

    @Bean
    public JtaTransactionManager jtaTransactionManager(
            @Qualifier("atomikosUserTransaction") UserTransaction ut,
            @Qualifier("atomikosUserTransactionManager") UserTransactionManager utm
    ) {
        return new JtaTransactionManager(ut, utm);
    }


    @Bean(name = "masterGroupXa")
    public XADataSource masterGroupXa() {
        DB2XADataSource xa = new DB2XADataSource();
        xa.setServerName(env.getProperty("spring.datasource.db2.host"));
        xa.setPortNumber(Integer.parseInt(Objects.requireNonNull(env.getProperty("spring.datasource.db2.port"))));
        xa.setDatabaseName(env.getProperty("spring.datasource.db2.database"));
        xa.setDriverType(4);
        xa.setUser(env.getProperty("spring.datasource.db2.user"));
        xa.setPassword(env.getProperty("spring.datasource.db2.password"));
//        xa.setCurrentSchema(env.getProperty("spring.datasource.db2.schema"));
        xa.setLoginTimeout(10);
        return xa;
    }

    @Bean(initMethod = "init", destroyMethod = "close", name = "masterGroupDataSource")
    public AtomikosDataSourceBean masterGroupDataSource(
            @Qualifier("masterGroupXa") XADataSource xa
    ) {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("masterGroupDb2");
        ds.setXaDataSource(xa);
        ds.setMinPoolSize(5);
        ds.setMaxPoolSize(20);
        ds.setBorrowConnectionTimeout(30);
        ds.setTestQuery("SELECT 1 FROM SYSIBM.SYSDUMMY1");
        return ds;
    }

    @Bean("masterGroupJdbc")
    public JdbcTemplate fromMasterGroupDs(
            @Qualifier("masterGroupDataSource") DataSource dataSource
    ) {
        return new JdbcTemplate(dataSource);
    }

    ////

    @Bean(name = "profileAdminXa")
    public XADataSource profileAdminXa() throws SQLException {
        OracleXADataSource xa = new OracleXADataSource();


        xa.setURL(env.getProperty("spring.datasource.oracle.url"));
        xa.setUser(env.getProperty("spring.datasource.oracle.username"));
        xa.setPassword(env.getProperty("spring.datasource.oracle.password"));
        Properties p = new Properties();
        p.setProperty("oracle.net.CONNECT_TIMEOUT", String.valueOf(10_000));
        p.setProperty("oracle.jdbc.ReadTimeOut", String.valueOf(120_000));
        xa.setConnectionProperties(p);
        return xa;
    }

    @Bean(initMethod = "init", destroyMethod = "close", name = "profileAdminDataSource")
    public AtomikosDataSourceBean profileAdminDataSource(
            @Qualifier("profileAdminXa") XADataSource xa
    ) {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("profileAdmin");
        ds.setXaDataSource(xa);
        ds.setMinPoolSize(5);
        ds.setMaxPoolSize(20);
        ds.setBorrowConnectionTimeout(30);
        ds.setTestQuery("SELECT 1 FROM DUAL");
        return ds;
    }

    @Bean("profileAdminJdbc")
    public JdbcTemplate fromProfileAdminDs(
            @Qualifier("profileAdminDataSource") DataSource dataSource
    ) {
        return new JdbcTemplate(dataSource);
    }


    @Bean
    public LdapContextSource contextSource() {
        LdapContextSource contextSource = new LdapContextSource();
        contextSource.setUrl(env.getProperty("spring.ldap.urls"));
        contextSource.setUserDn(env.getProperty("spring.ldap.username"));
        contextSource.setPassword(env.getProperty("spring.ldap.password"));

        return contextSource;
    }
}

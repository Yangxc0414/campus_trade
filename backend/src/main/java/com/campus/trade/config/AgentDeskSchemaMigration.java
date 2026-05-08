package com.campus.trade.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@Order(-1)
@RequiredArgsConstructor
public class AgentDeskSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Value("${app.database.expected-index-tablespace:}")
    private String expectedIndexTablespace;

    @Value("${app.database.expected-lob-tablespace:}")
    private String expectedLobTablespace;

    @Override
    public void run(ApplicationArguments args) {
        createSequenceIfMissing("AGENT_DESK_SESSION_SEQ");
        createSequenceIfMissing("AGENT_DESK_MESSAGE_SEQ");
        createSessionTableIfMissing();
        createMessageTableIfMissing();
        createIndexIfMissing(
            "IDX_AGENT_DESK_SESSION_OWNER",
            """
                CREATE INDEX IDX_AGENT_DESK_SESSION_OWNER
                ON AGENT_DESK_SESSION (OWNER_ID, LAST_MESSAGE_TIME, SESSION_ID)%s
                """.formatted(tablespaceClause(expectedIndexTablespace))
        );
        createIndexIfMissing(
            "IDX_AGENT_DESK_MSG_SESSION",
            """
                CREATE INDEX IDX_AGENT_DESK_MSG_SESSION
                ON AGENT_DESK_MESSAGE (SESSION_ID, CREATE_TIME, MESSAGE_ID)%s
                """.formatted(tablespaceClause(expectedIndexTablespace))
        );
        createOrReplaceTrigger(
            "TRG_AGENT_DESK_SESSION_ID",
            """
                CREATE OR REPLACE TRIGGER TRG_AGENT_DESK_SESSION_ID
                BEFORE INSERT ON AGENT_DESK_SESSION
                FOR EACH ROW
                WHEN (NEW.SESSION_ID IS NULL)
                BEGIN
                    SELECT AGENT_DESK_SESSION_SEQ.NEXTVAL INTO :NEW.SESSION_ID FROM DUAL;
                END;
                """
        );
        createOrReplaceTrigger(
            "TRG_AGENT_DESK_MESSAGE_ID",
            """
                CREATE OR REPLACE TRIGGER TRG_AGENT_DESK_MESSAGE_ID
                BEFORE INSERT ON AGENT_DESK_MESSAGE
                FOR EACH ROW
                WHEN (NEW.MESSAGE_ID IS NULL)
                BEGIN
                    SELECT AGENT_DESK_MESSAGE_SEQ.NEXTVAL INTO :NEW.MESSAGE_ID FROM DUAL;
                END;
                """
        );
    }

    private void createSessionTableIfMissing() {
        if (objectExists("AGENT_DESK_SESSION", "TABLE")) {
            return;
        }
        jdbcTemplate.execute(
            """
                CREATE TABLE AGENT_DESK_SESSION (
                    SESSION_ID NUMBER(19) NOT NULL,
                    OWNER_ID NUMBER(19) NOT NULL,
                    TITLE VARCHAR2(120 CHAR) NOT NULL,
                    CREATE_TIME TIMESTAMP NOT NULL,
                    LAST_MESSAGE_TIME TIMESTAMP NOT NULL,
                    LAST_MESSAGE_PREVIEW VARCHAR2(200 CHAR),
                    LAST_MESSAGE_ROLE VARCHAR2(20 CHAR),
                    MESSAGE_COUNT NUMBER(10) DEFAULT 0 NOT NULL,
                    CONSTRAINT PK_AGENT_DESK_SESSION PRIMARY KEY (SESSION_ID),
                    CONSTRAINT FK_AGDS_SESSION_OWNER FOREIGN KEY (OWNER_ID) REFERENCES USER_INFO (USER_ID),
                    CONSTRAINT CK_AGDS_SESSION_MSG_COUNT CHECK (MESSAGE_COUNT >= 0),
                    CONSTRAINT CK_AGDS_SESSION_LAST_ROLE CHECK (
                        LAST_MESSAGE_ROLE IS NULL OR LAST_MESSAGE_ROLE IN ('USER', 'ASSISTANT', 'SYSTEM')
                    )
                )
                """
        );
    }

    private void createMessageTableIfMissing() {
        if (objectExists("AGENT_DESK_MESSAGE", "TABLE")) {
            return;
        }
        String lobClause = StringUtils.hasText(expectedLobTablespace)
            ? " LOB (PAYLOAD_JSON) STORE AS (TABLESPACE " + expectedLobTablespace + ")"
            : "";
        jdbcTemplate.execute(
            """
                CREATE TABLE AGENT_DESK_MESSAGE (
                    MESSAGE_ID NUMBER(19) NOT NULL,
                    SESSION_ID NUMBER(19) NOT NULL,
                    SENDER_ID NUMBER(19),
                    MESSAGE_ROLE VARCHAR2(20 CHAR) NOT NULL,
                    MESSAGE_TEXT VARCHAR2(2000 CHAR) NOT NULL,
                    MESSAGE_INTENT VARCHAR2(40 CHAR),
                    PAYLOAD_JSON CLOB,
                    CREATE_TIME TIMESTAMP NOT NULL,
                    CONSTRAINT PK_AGENT_DESK_MESSAGE PRIMARY KEY (MESSAGE_ID),
                    CONSTRAINT FK_AGDS_MSG_SESSION FOREIGN KEY (SESSION_ID) REFERENCES AGENT_DESK_SESSION (SESSION_ID),
                    CONSTRAINT FK_AGDS_MSG_SENDER FOREIGN KEY (SENDER_ID) REFERENCES USER_INFO (USER_ID),
                    CONSTRAINT CK_AGDS_MSG_ROLE CHECK (MESSAGE_ROLE IN ('USER', 'ASSISTANT', 'SYSTEM'))
                )%s
                """.formatted(lobClause)
        );
    }

    private void createSequenceIfMissing(String sequenceName) {
        if (objectExists(sequenceName, "SEQUENCE")) {
            return;
        }
        jdbcTemplate.execute("CREATE SEQUENCE " + sequenceName + " START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE");
    }

    private void createIndexIfMissing(String indexName, String ddl) {
        if (objectExists(indexName, "INDEX")) {
            return;
        }
        jdbcTemplate.execute(ddl);
    }

    private void createOrReplaceTrigger(String triggerName, String ddl) {
        jdbcTemplate.execute(ddl);
        if (!objectExists(triggerName, "TRIGGER")) {
            throw new IllegalStateException("Failed to create trigger " + triggerName);
        }
    }

    private boolean objectExists(String objectName, String objectType) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_OBJECTS
                WHERE OBJECT_NAME = ?
                  AND OBJECT_TYPE = ?
                """,
            Integer.class,
            objectName,
            objectType
        );
        return count != null && count > 0;
    }

    private String tablespaceClause(String tablespace) {
        return StringUtils.hasText(tablespace) ? " TABLESPACE " + tablespace : "";
    }
}

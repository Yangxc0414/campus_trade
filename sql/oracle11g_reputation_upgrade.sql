SET DEFINE OFF;

DECLARE
    PROCEDURE ensure_column(p_column_name VARCHAR2, p_definition VARCHAR2) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_count
          FROM USER_TAB_COLUMNS
         WHERE TABLE_NAME = 'REVIEW'
           AND COLUMN_NAME = UPPER(p_column_name);

        IF v_count = 0 THEN
            EXECUTE IMMEDIATE 'ALTER TABLE REVIEW ADD (' || p_column_name || ' ' || p_definition || ')';
        END IF;
    END;

    PROCEDURE ensure_constraint(p_constraint_name VARCHAR2, p_sql VARCHAR2) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_count
          FROM USER_CONSTRAINTS
         WHERE TABLE_NAME = 'REVIEW'
           AND CONSTRAINT_NAME = UPPER(p_constraint_name);

        IF v_count = 0 THEN
            EXECUTE IMMEDIATE p_sql;
        END IF;
    END;
BEGIN
    ensure_column('DESCRIPTION_MATCH_SCORE', 'NUMBER');
    ensure_column('COMMUNICATION_SCORE', 'NUMBER');
    ensure_column('PUNCTUALITY_SCORE', 'NUMBER');

    EXECUTE IMMEDIATE '
        UPDATE REVIEW
           SET DESCRIPTION_MATCH_SCORE = NVL(DESCRIPTION_MATCH_SCORE, RATING),
               COMMUNICATION_SCORE = NVL(COMMUNICATION_SCORE, RATING),
               PUNCTUALITY_SCORE = NVL(PUNCTUALITY_SCORE, RATING)
    ';

    ensure_constraint(
        'CK_REVIEW_DESC_SCORE',
        'ALTER TABLE REVIEW ADD CONSTRAINT CK_REVIEW_DESC_SCORE CHECK (DESCRIPTION_MATCH_SCORE BETWEEN 1 AND 5)'
    );
    ensure_constraint(
        'CK_REVIEW_COMM_SCORE',
        'ALTER TABLE REVIEW ADD CONSTRAINT CK_REVIEW_COMM_SCORE CHECK (COMMUNICATION_SCORE BETWEEN 1 AND 5)'
    );
    ensure_constraint(
        'CK_REVIEW_PUNCTUALITY_SCORE',
        'ALTER TABLE REVIEW ADD CONSTRAINT CK_REVIEW_PUNCTUALITY_SCORE CHECK (PUNCTUALITY_SCORE BETWEEN 1 AND 5)'
    );

    COMMIT;
END;
/

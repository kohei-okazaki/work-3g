RUNSCRIPT FROM 'classpath:org/springframework/batch/core/schema-h2.sql';

CREATE TABLE STEP_WRITE (
    RUN_ID VARCHAR(80) PRIMARY KEY
);

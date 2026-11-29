-- SIGMA schema (SQLite). Run with PRAGMA foreign_keys = ON.
-- Design rule: academic history must outlive accounts, so academic_records references the SUBJECT by FK
-- but the STUDENT only by a plain student_no key (no FK, no cascade). Deleting a teacher or a student
-- therefore can never delete or orphan-block grade rows.
PRAGMA foreign_keys = ON;

CREATE TABLE campuses    (name TEXT PRIMARY KEY);
CREATE TABLE departments (code TEXT PRIMARY KEY, full_name TEXT);
CREATE TABLE campus_departments (
  campus TEXT NOT NULL REFERENCES campuses(name), department TEXT NOT NULL REFERENCES departments(code),
  PRIMARY KEY (campus, department));
CREATE TABLE programs (                       -- one row per selectable program (majors are separate rows)
  id TEXT PRIMARY KEY, department TEXT NOT NULL REFERENCES departments(code), label TEXT NOT NULL);

CREATE TABLE subjects (
  code TEXT PRIMARY KEY,
  description TEXT NOT NULL,
  program_id TEXT NOT NULL REFERENCES programs(id),
  year_level INTEGER NOT NULL CHECK (year_level BETWEEN 1 AND 4),
  semester   INTEGER NOT NULL CHECK (semester IN (1,2)),
  category   TEXT NOT NULL CHECK (category IN ('IT','ITELECT','GEC','GE ELEC','PATHFit','NSTP')),
  field      TEXT NOT NULL CHECK (field IN ('MAJOR','MINOR')),
  description_truncated INTEGER NOT NULL DEFAULT 0,
  -- data-level guard: category and field must agree (IT/ITELECT = MAJOR, the rest = MINOR)
  CHECK ((category IN ('IT','ITELECT') AND field='MAJOR') OR (category NOT IN ('IT','ITELECT') AND field='MINOR')),
  -- data-level guard: subjects may only exist for CCMS - BSIT
  CHECK (program_id = 'CCMS-BSIT'));

CREATE TABLE subject_prerequisites (
  subject_code      TEXT NOT NULL REFERENCES subjects(code) ON DELETE CASCADE,
  prerequisite_code TEXT NOT NULL REFERENCES subjects(code) ON DELETE RESTRICT,
  PRIMARY KEY (subject_code, prerequisite_code),
  CHECK (subject_code <> prerequisite_code));   -- longer cycles are rejected by SubjectCatalog

CREATE TABLE accounts (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  role TEXT NOT NULL CHECK (role IN ('ADMIN','TEACHER','STUDENT')),
  full_name TEXT NOT NULL, email TEXT NOT NULL UNIQUE,
  login_id  TEXT NOT NULL UNIQUE,              -- Faculty ID or Student ID
  password_hash TEXT NOT NULL);                -- PBKDF2 string from PasswordHasher, never plaintext

CREATE TABLE teachers (
  account_id INTEGER PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
  faculty_rank TEXT NOT NULL CHECK (faculty_rank IN ('Instructor I','Instructor II','Instructor III')),
  campus TEXT NOT NULL REFERENCES campuses(name), department TEXT NOT NULL REFERENCES departments(code),
  program_id TEXT NOT NULL REFERENCES programs(id));
CREATE TABLE teacher_subjects (               -- independent of student enrollment
  teacher_id INTEGER NOT NULL REFERENCES teachers(account_id) ON DELETE CASCADE,
  subject_code TEXT NOT NULL REFERENCES subjects(code) ON DELETE RESTRICT,
  field TEXT NOT NULL CHECK (field IN ('MAJOR','MINOR')),
  PRIMARY KEY (teacher_id, subject_code));

CREATE TABLE students (
  account_id INTEGER PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
  campus TEXT NOT NULL REFERENCES campuses(name), department TEXT NOT NULL REFERENCES departments(code),
  program_id TEXT NOT NULL REFERENCES programs(id),
  year_level INTEGER NOT NULL CHECK (year_level BETWEEN 1 AND 4),
  block TEXT NOT NULL CHECK (block IN ('A','B','C','D')),
  classification TEXT NOT NULL CHECK (classification IN ('REGULAR','IRREGULAR')),
  current_semester INTEGER NOT NULL CHECK (current_semester IN (1,2)));
CREATE TABLE student_enrollments (            -- enrollment is NOT completion
  student_id INTEGER NOT NULL REFERENCES students(account_id) ON DELETE CASCADE,
  subject_code TEXT NOT NULL REFERENCES subjects(code) ON DELETE RESTRICT,
  PRIMARY KEY (student_id, subject_code));

CREATE TABLE academic_records (               -- history; survives teacher AND student deletion
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  student_no   TEXT NOT NULL,                 -- deliberately NOT a foreign key
  subject_code TEXT NOT NULL REFERENCES subjects(code) ON DELETE RESTRICT,
  status TEXT NOT NULL CHECK (status IN ('PASSED','FAILED','INCOMPLETE','IN_PROGRESS')),
  grade  TEXT,                                -- free text: the design defines no grade scale or passing mark
  recorded_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE INDEX idx_records_student ON academic_records(student_no, subject_code);

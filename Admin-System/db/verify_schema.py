import sqlite3, csv, sys
db = sqlite3.connect(":memory:"); db.executescript(open("schema.sql").read())
ok = lambda n, c: print(("PASS " if c else "FAIL ") + n) or (c or sys.exit(1))
def raises(sql, *a):
    try: db.execute(sql, a); return False
    except sqlite3.IntegrityError: return True

# load institution + catalog from the SAME csv files the Java code reads
res = "../src/main/resources/"
rows = [l.rstrip("\n").split("|") for l in open(res+"institution.csv") if l.strip() and not l.startswith("#")]
for r in rows:
    if r[0]=="C": db.execute("insert into campuses values(?)",(r[1],))
for r in rows:
    if r[0]=="D": db.execute("insert into departments values(?,?)",(r[1], r[2] or None))
for r in rows:
    if r[0]=="CD": db.execute("insert into campus_departments values(?,?)",(r[1],r[2]))
for r in [r for r in rows if r[0]=="P"]:
    db.execute("insert into programs values(?,?,?)",(r[1],r[2],r[3]))
from re import match
n=0
for l in open(res+"subjects.csv"):
    if not l.strip() or l.startswith("#"): continue
    code,desc,prog,y,s,tr = l.rstrip("\n").split("|")
    cat = "ITELECT" if code.startswith("ITELECT") else "IT" if code.startswith("IT-") else "GEC" if code.startswith("GEC") else "GE ELEC" if code.startswith("GE ELEC") else "PATHFit" if code.startswith("PATHFit") else "NSTP"
    db.execute("insert into subjects values(?,?,?,?,?,?,?,?)",(code,desc,prog,int(y),int(s),cat,"MAJOR" if cat in("IT","ITELECT") else "MINOR",int(tr)))
    n+=1
ok("51 subjects load under constraints", n==51 and db.execute("select count(*) from subjects").fetchone()[0]==51)
ok("category/field mismatch rejected", raises("insert into subjects values('IT-900','x','CCMS-BSIT',1,1,'IT','MINOR',0)"))
ok("non-BSIT subject rejected at data level", raises("insert into subjects values('IT-901','x','CCMS-BSIS',1,1,'IT','MAJOR',0)"))
ok("duplicate subject rejected", raises("insert into subjects values('IT-100','x','CCMS-BSIT',1,1,'IT','MAJOR',0)"))
ok("self prerequisite rejected", raises("insert into subject_prerequisites values('IT-101','IT-101')"))
ok("prerequisite must reference real subject", raises("insert into subject_prerequisites values('IT-102','IT-999')"))

db.execute("insert into accounts(role,full_name,email,login_id,password_hash) values('TEACHER','T One','t@x.com','11111','h')")
db.execute("insert into teachers values(1,'Instructor I','Main Campus','CCMS','CCMS-BSIT')")
db.execute("insert into teacher_subjects values(1,'IT-101','MAJOR')")
db.execute("insert into accounts(role,full_name,email,login_id,password_hash) values('STUDENT','S One','s@x.com','26-0001','h')")
db.execute("insert into students values(2,'Main Campus','CCMS','CCMS-BSIT',2,'B','IRREGULAR',1)")
db.execute("insert into student_enrollments values(2,'IT-101')")
db.execute("insert into academic_records(student_no,subject_code,status,grade) values('26-0001','IT-101','FAILED','5.0')")
ok("bad block rejected", raises("insert into students values(3,'Main Campus','CCMS','CCMS-BSIT',1,'Z','REGULAR',1)"))
ok("duplicate enrollment rejected", raises("insert into student_enrollments values(2,'IT-101')"))
ok("duplicate email rejected", raises("insert into accounts(role,full_name,email,login_id,password_hash) values('TEACHER','Dup','t@x.com','2','h')"))

db.execute("delete from accounts where id=1")
ok("delete teacher: assignments go, grade rows untouched", db.execute("select count(*) from teacher_subjects").fetchone()[0]==0 and db.execute("select count(*) from academic_records").fetchone()[0]==1)
db.execute("delete from accounts where id=2")
ok("delete student: enrollment goes, historical grade row preserved", db.execute("select count(*) from student_enrollments").fetchone()[0]==0 and db.execute("select count(*) from academic_records").fetchone()[0]==1)
ok("subject with history cannot be deleted (RESTRICT)", raises("delete from subjects where code='IT-101'"))
print("schema OK")

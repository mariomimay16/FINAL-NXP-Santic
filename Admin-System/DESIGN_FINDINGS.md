# SIGMA – design inspection findings

Source inspected: `ADMIN-SYSTEM.svg` (100 embedded 1280×800 screens; no live text). The Canva link itself was not opened.
Every screen was reviewed; screens 000–001 (institution lists), 012/019 (profiles), 043/057/079–082 (catalog boards), 095–096 (locking) read at full size.

## Established by the design (implemented as data)
- 6 campuses, 9 departments, programs and majors (labels verbatim) → `institution.csv`
- Campus→Department only where the Dashboard filter shows it: Main = CAS, CBPA, COENG, CCMS; Jose Panganiban = COTT; Mercedes = CFAST; Labo = CANR
- Full BSIT subject catalog, 1st–4th year, both semesters, majors and minors (51 subjects) → `subjects.csv`
- Fields: Teacher (Full Name, Faculty ID, Email, Initial Password, Campus, Department, Faculty Rank Instructor I/II/III, Program, Assigned Subjects); Student (Full Name, Student ID, Email, Initial Password, Campus, Department, Classification, Program, Year Level, Block A–D, Semester, Subjects)
- Only two sidebar pages (Dashboard, Create New Account) + Logout; profile pop-ups with Edit/Delete; "Unsaved Changes" dialog; Add Subject dialog (Year, Semester, Code prefix, Code number, Name)

## NOT established (left unfilled, not invented)
| Item | State |
|---|---|
| **Prerequisites** | None stated anywhere. Design greys out IT-102 (with IT-101 ticked) and IT-103 but never says what unlocks them. `prerequisites.csv` is intentionally empty. |
| Passing grade / grade scale / grade records | Not shown. Engine only counts a record with status PASSED. |
| Full names of truncated subjects | IT-105, 107, 114, 117, 124, PATHFit 3, PATHFit 4 are cut off in the design; stored as visible and flagged `truncated` |
| Minor subjects for 3rd Y 2nd sem, 4th Y both sems | None shown (only GEC9 at 3Y1S). Regular students there get only what is shown. |
| Teacher/student sample accounts | Names/IDs visible but passwords and teacher semesters are not; not seeded |
| Admin login / default admin credentials | No login screen in the design |

## Design vs. master-prompt conflicts (prompt followed)
1. Irregular screens 095/096 list a 2nd-semester subject (IT-102) and "Second Semester / Third Year Subjects" dividers while First Semester is selected. Prompt §8.2 forbids future-term retrieval → enforced strictly.
2. Student form shows a "Faculty Rank" label in the student enrollment row (screens 059/066) – design leftover; replaced by Classification.
3. Student profile shows "Year & Block" combined and no Current Semester; semester is taken from the Subjects-section dropdown.
4. No **Change Password** button exists in the design; prompt §5.7 requires one → add as a separate button.
5. Typos kept verbatim: "Compentency", "BS IFORMATION TECH..", "BS INFROMATION SYS..", "BS PSYCHOGY".
6. Code formats are inconsistent in the design (IT-101 vs GEC5 vs GE ELEC 7); canonical forms follow the catalog boards.

## Decisions to confirm
- A subject already PASSED is shown as Completed and is not re-enrollable (prompt lists "retaking" but only for non-passed subjects).
- No minimum password length is enforced (none specified).

## GUI build notes
- Screens built: Dashboard (stats, search, role-dependent filters, results, View), Create New Account (Teacher/Student forms), Teacher/Student profile pop-ups (Edit, Change Password, Delete, Unsaved Changes dialog), Add Subject dialog.
- Not in the design but required by the prompt: Change Password button, per-subject validation messages, delete confirmation.
- No login screen exists in the design, so the app opens directly on the Admin Dashboard; Logout closes the app.
- No sample accounts are seeded (their passwords are not visible in the design). The Dashboard starts empty.
- Storage is a tab-separated file in ~/.sigma (JDBC not available at build time); db/schema.sql is the relational target.
- Grade/academic records have no screen in the design, so none exist yet; prerequisites therefore never lock until records and prerequisites are provided.
- The JavaFX screens were written without a JavaFX SDK available and have NOT been compiled or run by me. The rule/account layers beneath them are tested (131 checks).


## Update: institution data supplied by the project owner
- Campus, department and program names now come from the owner-supplied list (full official names), replacing the truncated labels in the prototype.
- Abano Campus -> College of Education (COED). Entienza Campus -> College of Entienza. Every campus now has its department(s).
- A program with majors is offered once per major under its full name, e.g. "Bachelor of Science in Business Administration Major in Business Economics". The bare "Major in:" parent is not selectable.
- Spelling follows the list heading ("Bachelor of Secondary Education"), not the example line that omitted "of".
- Department dropdowns keep the short codes shown in the prototype; profiles show the full department name.
- Icons: the app/desktop icon is the dark NXP SANTIC logo from ICON.svg (circle-cropped). The password eye / eye-slash icons are cut from the same file.

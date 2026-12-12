## Database Schema

The database schema outlines the structure of the application's data. It consists of several interconnected tables:

*   **User:** The central table, storing basic user information like name, email, and password.
*   **FamilyMember:** Allows users to manage medications for family members. It's linked to the `User` table.
*   **Doctor:** Stores information about a user's doctors, including their name, specialization, and phone number.
*   **Medication:** Tracks specific medications for each family member, including dosage, stock count, and notes. It's linked to the `FamilyMember` and `MedicineInfo` tables.
*   **MedicineInfo:** A general table for medication details, such as brand and generic names.
*   **Alarm:**  Defines medication reminders with time and frequency. It's linked to the `Medication` table.
*   **LogHistory:** Records when a medication was taken or skipped. It's linked to the `Medication` table.
*   **Appointment:** Keeps track of doctor's appointments.
*   **Prescription:** Stores user-uploaded prescription images and descriptions.
*   **Pharmacy:** Contains information about pharmacies, including their location and operating hours.
*   **EmergencyInfo:** Stores critical information for emergencies, such as allergies and emergency contacts.

## Wireframe

The wireframe illustrates the layout and user flow of the "Med Help" mobile application. Here are the key screens and features:

*   **Authentication:** The app starts with standard "Create Account" and "Sign In" screens.
*   **Dashboard:** This is the main screen, displaying a list of upcoming medication reminders for the user.
*   **Bottom Navigation:** The app features a main navigation bar at the bottom with four tabs:
    *   **Dashboard:** The main screen.
    *   **Family:** To manage family members' medications.
    *   **Doctors:** To view a list of saved doctors.
    *   **More:** A menu for accessing additional features.
*   **"More" Screen Features:**
    *   **Generic Finder:** A tool to search for information about medications.
    *   **Low Stock Reminders:** A list of medications that are running low.
    *   **Nearby Pharmacies:** Shows a list of pharmacies, likely with a map.
    *   **My Prescriptions:** A gallery of the user's prescription images.
    *   **Log History:** A log of medication adherence.
    *   **Emergency Info:** A screen to manage the user's emergency medical information.

In summary, the project appears to be a comprehensive medication management application that allows users to track their medications, manage prescriptions, find pharmacies, and keep important medical information readily available.

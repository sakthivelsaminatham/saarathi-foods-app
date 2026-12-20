SAARATHI FOODS – app outside Claude
===================================

Files in this folder
- index.html .............. the app
- firebase-config.js ...... put your Firebase settings here (step 2)
- firestore.rules ......... safety rule for your data (step 3)
- manifest.json + icons ... so the app can be added to the phone home screen

A) ONE PHONE ONLY (no setup)
Put the folder on any website host and open index.html.
Data is kept only on that phone's browser. Other phones will not see it.

B) MANY PHONES, SAME DATA (free Firebase account, about 15 minutes)
1. Go to console.firebase.google.com, sign in with a Google account,
   click "Add project", name it e.g. saarathi-foods.
2. In the project: click the </> (Web) icon, register an app,
   copy the "firebaseConfig" values into firebase-config.js
   (replace the line  window.FB_CONFIG = null;  — see the example in that file).
3. Build > Firestore Database > Create database (choose a region in India, e.g. asia-south1).
   Open the "Rules" tab, paste the text from firestore.rules, click Publish.
4. Build > Authentication > Get started > Email/Password > Enable.
   Users tab > Add user: add an email + password for yourself and for each staff member.
5. Put this folder on a website host (Firebase Hosting, GitHub Pages or similar) and open the link.
6. Everyone signs in with the email + password from step 4.
   Then, inside the app, set your Owner PIN in More > Users & roles,
   and add staff as Secondary admin / Bill manager / Salesman with their phone + PIN.

Notes
- Only people you add in step 4 can open the data.
- The "Ask Claude" feature works only inside Claude, not in this version.
- Data already typed into the Claude version is not copied automatically:
  in the Claude version use More > Backup & restore to download a backup,
  then restore it in this version.

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!doctype html>
<html lang="fr">
<head>
  <meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title>RH · Recrutement & intégration</title>
  <style>
    :root{--bg:#f4f6fa;--panel:#fff;--ink:#172033;--muted:#65718a;--line:#e4e8f0;--accent:#335eea;--good:#16794b;--bad:#b42318}
    *{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.5 Inter,system-ui,Segoe UI,sans-serif}
    header{background:#111b35;color:#fff;padding:22px max(24px,calc((100% - 1180px)/2));display:flex;justify-content:space-between;align-items:center;gap:18px}
    header strong{font-size:18px;letter-spacing:.02em}header span{color:#c3cce1;font-size:13px}
    main{max-width:1180px;margin:28px auto;padding:0 22px}.intro{display:flex;justify-content:space-between;align-items:end;gap:20px;margin-bottom:22px}.intro h1{margin:0;font-size:28px}.intro p{margin:5px 0 0;color:var(--muted)}
    .status{font-size:12px;padding:6px 10px;border-radius:20px;background:#e9eefc;color:#2948aa;white-space:nowrap}
    .grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px}.card{background:var(--panel);border:1px solid var(--line);border-radius:14px;padding:20px;box-shadow:0 4px 16px #1d2b4b08}.card h2{font-size:17px;margin:0 0 14px}.wide{grid-column:1/-1}
    label{display:block;font-size:12px;font-weight:650;color:var(--muted);margin:10px 0 4px}input,select,textarea{width:100%;padding:10px 11px;border:1px solid #d8deea;border-radius:8px;background:#fff;font:inherit;color:var(--ink)}textarea{min-height:70px;resize:vertical}
    .row{display:grid;grid-template-columns:1fr 1fr;gap:10px}.actions{display:flex;gap:9px;flex-wrap:wrap;margin-top:14px}button{border:0;border-radius:8px;padding:10px 14px;background:var(--accent);color:#fff;font-weight:650;cursor:pointer}button.secondary{background:#edf1fb;color:#243b80}button:disabled{opacity:.55;cursor:wait}
    .result{margin-top:10px;color:var(--muted);font-size:13px;white-space:pre-wrap;overflow-wrap:anywhere}.table-wrap{overflow:auto}table{border-collapse:collapse;width:100%;font-size:13px}th,td{text-align:left;padding:10px;border-bottom:1px solid var(--line);vertical-align:top}th{color:var(--muted);font-weight:650;background:#fafbfe}.pill{display:inline-block;border-radius:20px;padding:3px 8px;background:#eef2fa;font-size:11px}
    .notice{background:#fff8e7;border:1px solid #f1dfad;color:#735515;padding:12px;border-radius:9px;font-size:13px;margin-top:12px}.footer{color:var(--muted);font-size:12px;margin:22px 0 36px}
    @media(max-width:760px){.grid{grid-template-columns:1fr}.wide{grid-column:auto}.intro{align-items:start;flex-direction:column}header{align-items:start;flex-direction:column}.row{grid-template-columns:1fr}}
  </style>
</head>
<body>
<header><strong>RH / TALENT OPERATIONS</strong><span>ESSTHS · SOA & Services Web · 2026–2027</span></header>
<main>
  <div class="intro"><div><h1>Recrutement & intégration</h1><p>Suivi des offres, candidatures, entretiens et onboarding.</p></div><span class="status" id="health">Vérification des services…</span></div>
  <section class="grid">
    <article class="card"><h2>Créer une offre</h2>
      <form id="offerForm"><label>Titre</label><input name="titre" required placeholder="Développeur Java"><div class="row"><div><label>Département</label><input name="departement" required placeholder="IT"></div><div><label>Statut</label><select name="statut"><option>OUVERTE</option><option>FERMEE</option></select></div></div><label>Description</label><textarea name="description" placeholder="Missions et compétences…"></textarea><div class="actions"><button>Publier l’offre</button></div></form><div class="result" id="offerResult"></div>
    </article>
    <article class="card"><h2>Enregistrer une candidature</h2>
      <form id="candidateForm"><label>ID de l’offre</label><input name="offreId" type="number" min="1" required><div class="row"><div><label>Nom</label><input name="nom" required></div><div><label>Prénom</label><input name="prenom" required></div></div><label>E-mail</label><input name="email" type="email" required><div class="row"><div><label>Téléphone</label><input name="telephone"></div><div><label>CV URL</label><input name="cvUrl" type="url"></div></div><label>Message</label><textarea name="message"></textarea><div class="actions"><button>Enregistrer</button></div></form><div class="result" id="candidateResult"></div>
    </article>
    <article class="card"><h2>Planifier un entretien</h2>
      <form id="interviewForm"><div class="row"><div><label>ID candidature</label><input name="candidatureId" type="number" min="1" required></div><div><label>ID intervieweur</label><input name="intervieweurId" type="number" min="1" required></div></div><div class="row"><div><label>Date et heure</label><input name="dateHeure" type="datetime-local" required></div><div><label>Durée (minutes)</label><input name="dureeMinutes" type="number" min="15" max="240" value="45"></div></div><label>Lieu</label><input name="lieu" placeholder="Salle B2"><div class="actions"><button>Planifier</button></div></form><div class="result" id="interviewResult"></div>
    </article>
    <article class="card"><h2>Feedback & décision</h2>
      <form id="decisionForm"><label>ID entretien</label><input name="id" type="number" min="1" required><div class="row"><div><label>Note (1–5)</label><input name="note" type="number" min="1" max="5" value="4" required></div><div><label>Décision</label><select name="decision"><option value="EMBAUCHER">Embaucher</option><option value="REFUSER">Refuser</option></select></div></div><label>Feedback</label><textarea name="feedback" required placeholder="Évaluation technique et comportementale"></textarea><label>Commentaire décision</label><input name="commentaire" placeholder="Synthèse RH"><div class="actions"><button>Enregistrer feedback + décision</button></div></form><div class="result" id="decisionResult"></div>
    </article>
    <article class="card wide"><h2>Déclencher l’intégration (Saga REST + SOAP)</h2>
      <form id="onboardingForm"><div class="row"><div><label>ID candidature approuvée</label><input name="candidatureId" required></div><div><label>E-mail professionnel</label><input name="emailPro" type="email" required></div></div><div class="row"><div><label>Rôle / profil</label><input name="role" required placeholder="DEVELOPPEUR"></div><div><label>Type de matériel</label><select name="typeMateriel"><option>PC-PORTABLE</option><option>POSTE-FIXE</option><option>ECRAN</option><option>RUPTURE (test compensation)</option></select></div></div><div class="actions"><button>Exécuter onboarding</button><button type="button" class="secondary" id="refresh">Actualiser les listes</button></div></form><div class="result" id="onboardingResult"></div><div class="notice">L’intégration exige une décision <b>EMBAUCHER</b> déjà enregistrée. En cas d’échec de compensation, le dossier reste en <b>EMBAUCHE_EN_COURS</b> et nécessite une intervention manuelle.</div>
    </article>
    <article class="card wide"><div class="actions" style="justify-content:space-between;margin-top:0"><h2 style="margin:0">Vue opérationnelle</h2><button class="secondary" type="button" id="reload">Recharger</button></div><div class="row"><div><h3>Offres</h3><div class="table-wrap" id="offers"></div></div><div><h3>Candidatures</h3><div class="table-wrap" id="candidates"></div></div></div><h3>Entretiens</h3><div class="table-wrap" id="interviews"></div></article>
  </section>
  <p class="footer">Portail pédagogique. Les services utilisent des bases H2 locales ; le provisioning SOAP est simulé et les notifications sont journalisées.</p>
</main>
<script>
const api=(service,path,method='GET',body=null)=>fetch(`api.jsp?service=${service}&path=${encodeURIComponent(path)}`,{method,headers:body?{'Content-Type':'application/json'}:{},body:body?JSON.stringify(body):undefined}).then(async r=>{const t=await r.text();let d;try{d=t?JSON.parse(t):null}catch{d=t}if(!r.ok)throw new Error(typeof d==='string'?d:(d?.message||d?.error||`HTTP ${r.status}`));return d});
const formData=f=>Object.fromEntries(new FormData(f).entries());
const show=(id,value)=>document.getElementById(id).textContent=typeof value==='string'?value:JSON.stringify(value,null,2);
const submit=(id,fn)=>document.getElementById(id).addEventListener('submit',async e=>{e.preventDefault();const b=e.submitter;b.disabled=true;try{const v=await fn(formData(e.target));show(id.replace('Form','Result'),v);await loadAll()}catch(err){show(id.replace('Form','Result'),`Erreur : ${err.message}`)}finally{b.disabled=false}});
submit('offerForm',d=>api('candidature','/offres','POST',d));
submit('candidateForm',d=>{d.offreId=Number(d.offreId);return api('candidature','/candidatures','POST',d)});
submit('interviewForm',d=>{d.candidatureId=Number(d.candidatureId);d.intervieweurId=Number(d.intervieweurId);d.dureeMinutes=Number(d.dureeMinutes);d.dateHeure=d.dateHeure.length===16?d.dateHeure+':00':d.dateHeure;return api('entretien','/entretiens','POST',d)});
submit('decisionForm',async d=>{const id=d.id;await api('entretien',`/entretiens/${id}/feedback`,'POST',{note:Number(d.note),feedback:d.feedback});return api('entretien',`/entretiens/${id}/decision`,'POST',{decision:d.decision,commentaire:d.commentaire})});
submit('onboardingForm',d=>api('onboarding','/onboard','POST',d));
function table(items,cols){if(!Array.isArray(items)||!items.length)return '<p class="result">Aucune donnée</p>';return `<table><thead><tr>${cols.map(c=>`<th>${c[1]}</th>`).join('')}</tr></thead><tbody>${items.map(x=>`<tr>${cols.map(c=>`<td>${String(x[c[0]]??'—').replace(/[&<>"']/g,m=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]))}</td>`).join('')}</tr>`).join('')}</tbody></table>`}
async function loadAll(){const [offers,candidates,interviews]=await Promise.all([api('candidature','/offres'),api('candidature','/candidatures'),api('entretien','/entretiens')]);document.getElementById('offers').innerHTML=table(offers,[['id','ID'],['titre','Titre'],['departement','Département'],['statut','Statut']]);document.getElementById('candidates').innerHTML=table(candidates,[['id','ID'],['prenom','Prénom'],['nom','Nom'],['email','E-mail'],['statut','Statut']]);document.getElementById('interviews').innerHTML=table(interviews,[['id','ID'],['candidatureId','Candidature'],['intervieweurNom','Intervieweur'],['dateHeure','Date'],['decision','Décision']]);}
async function health(){const checks=[['Candidatures',()=>api('candidature','/offres')],['Entretiens',()=>api('entretien','/intervieweurs')],['Onboarding',()=>api('onboarding','/health')]];const results=await Promise.all(checks.map(async([n,f])=>{try{await f();return n+': OK'}catch{return n+': indisponible'}}));document.getElementById('health').textContent=results.join(' · ')}
document.getElementById('reload').onclick=loadAll;document.getElementById('refresh').onclick=loadAll;loadAll().catch(e=>{document.getElementById('offers').textContent=e.message});health();
</script>
</body></html>

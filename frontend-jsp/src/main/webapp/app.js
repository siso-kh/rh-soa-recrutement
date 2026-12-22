const api=(service,path,method='GET',body)=>fetch(`api.jsp?service=${service}&path=${encodeURIComponent(path)}`,{method,headers:body?{'Content-Type':'application/json'}:{},body:body&&JSON.stringify(body)}).then(async r=>{const t=await r.text();let d;try{d=t?JSON.parse(t):null}catch{d=t}if(!r.ok)throw new Error(typeof d==='string'?d:d?.message||d?.error||`HTTP ${r.status}`);return d});
const $=id=>document.getElementById(id);
const esc=v=>String(v??'').replace(/[&<>"']/g,m=>`&#${m.charCodeAt(0)};`);
const nice=s=>esc(s).replaceAll('_',' ').toLowerCase();
const date=s=>s?new Date(s).toLocaleString('fr-FR',{dateStyle:'medium',timeStyle:'short'}):'';
const item=(name,meta,extra='')=>`<div class="item"><span class="av">${esc(String(name)[0])}</span><div><strong>${esc(name)}</strong><p class="meta">${meta}</p></div>${extra}</div>`;
const tag=s=>`<span class="tag">${nice(s)}</span>`;
const list=(id,rows,fn,empty)=>{if($(id))$(id).innerHTML=rows.map(fn).join('')||`<p class="meta">${empty}</p>`};
const full=c=>`${c.prenom} ${c.nom}`;
const options=(form,name,rows,label,empty)=>{const s=$(form)?.elements[name];if(!s)return;const v=s.value;s.innerHTML=`<option value="">${rows.length?'Choisir…':empty}</option>`+rows.map(r=>`<option value="${esc(r.id)}">${esc(label(r))}</option>`).join('');s.value=v};
let O=[],C=[],E=[],I=[];
function render(){
  const q=($('q')?.value||'').toLowerCase(),st=$('st')?.value,match=(...a)=>a.join(' ').toLowerCase().includes(q);
  const names=new Map(C.map(c=>[c.id,full(c)])),who=e=>names.get(e.candidatureId)||`Candidature ${e.candidatureId}`;
  const person=c=>item(full(c),`${esc(c.offreTitre)}<br>${esc(c.email)}`,tag(c.statut));
  const meeting=e=>item(who(e),`${esc(date(e.dateHeure))} avec ${esc(e.intervieweurNom)}${e.lieu?', '+esc(e.lieu):''}`,tag(e.decision==='EN_ATTENTE'?e.statut:e.decision)+(e.decision==='EN_ATTENTE'&&e.statut!=='ANNULE'?`<button class="ghost" data-eval="${esc(e.id)}">Évaluer</button>`:''));
  list('offers',O.filter(o=>match(o.titre,o.departement)),o=>item(o.titre,`${esc(o.departement)}, publiée le ${esc(date(o.datePublication))}<br>${esc(o.description)}`,o.statut==='OUVERTE'?`<a class="btn" href="candidatures.jsp?offre=${esc(o.id)}">Postuler</a>`:tag(o.statut)),'Aucune offre. Publiez la première avec le formulaire.');
  list('candidates',C.filter(c=>(!st||c.statut===st)&&match(full(c),c.offreTitre,c.email)),person,'Aucune candidature à afficher.');
  list('interviews',E,meeting,'Aucun entretien. Planifiez-en un avec le formulaire.');
  list('recent',[...C].sort((a,b)=>b.id-a.id).slice(0,5),person,'Aucune candidature pour le moment.');
  list('upcoming',E.filter(e=>e.statut==='PLANIFIE').sort((a,b)=>a.dateHeure.localeCompare(b.dateHeure)).slice(0,5),meeting,'Aucun entretien prévu.');
  if($('stats'))$('stats').innerHTML=[['offres','Offres ouvertes',O.filter(o=>o.statut==='OUVERTE')],['candidatures','Candidatures',C],['entretiens','Entretiens planifiés',E.filter(e=>e.statut==='PLANIFIE')],['integration','Embauches confirmées',C.filter(c=>c.statut==='CONFIRMEE')]].map(([p,l,r])=>`<a class="box" href="${p}.jsp"><b>${r.length}</b>${l}</a>`).join('');
}
async function load(){
  const get=(s,p)=>api(s,p).catch(e=>{$('toast').textContent=`Erreur : ${e.message}`;return []});
  [O,C,E,I]=await Promise.all([get('candidature','/offres'),get('candidature','/candidatures'),get('entretien','/entretiens'),get('entretien','/intervieweurs?actif=true')]);
  options('candidateForm','offreId',O.filter(o=>o.statut==='OUVERTE'),o=>o.titre,'Aucune offre ouverte');
  options('interviewForm','candidatureId',C.filter(c=>['EN_ATTENTE','ENTRETIEN_PLANIFIE'].includes(c.statut)),c=>`${full(c)}, ${c.offreTitre}`,'Aucun candidat éligible');
  options('interviewForm','intervieweurId',I,full,'Ajoutez un intervieweur');
  const hired=new Set(E.filter(e=>e.decision==='EMBAUCHER').map(e=>e.candidatureId));
  options('onboardingForm','candidatureId',C.filter(c=>c.statut==='ENTRETIEN_PLANIFIE'&&hired.has(c.id)),full,'Aucun candidat retenu');
  render();
}
const submit=(id,fn)=>$(id)?.addEventListener('submit',async e=>{e.preventDefault();const f=e.target,b=e.submitter||f.querySelector('button');b.disabled=true;try{const r=await fn(Object.fromEntries(new FormData(f)));if(id==='onboardingForm')$('onboardingResult').textContent=JSON.stringify(r,null,2);f.reset();$('dlg')?.close();$('toast').textContent='Enregistré';await load()}catch(err){$('dlg')?.close();$('toast').textContent=`Erreur : ${err.message}`}finally{b.disabled=false;setTimeout(()=>$('toast').textContent='',6000)}});
submit('offerForm',d=>api('candidature','/offres','POST',d));
submit('candidateForm',d=>api('candidature','/candidatures','POST',{...d,offreId:+d.offreId}));
submit('interviewerForm',d=>api('entretien','/intervieweurs','POST',d));
submit('interviewForm',d=>api('entretien','/entretiens','POST',{...d,candidatureId:+d.candidatureId,intervieweurId:+d.intervieweurId,dureeMinutes:+d.dureeMinutes,dateHeure:d.dateHeure.length===16?d.dateHeure+':00':d.dateHeure}));
submit('decisionForm',async d=>{await api('entretien',`/entretiens/${d.id}/feedback`,'POST',{note:+d.note,feedback:d.feedback});return api('entretien',`/entretiens/${d.id}/decision`,'POST',{decision:d.decision,commentaire:d.commentaire})});
submit('onboardingForm',d=>api('onboarding','/onboard','POST',d));
document.addEventListener('click',e=>{const id=e.target.dataset.eval;if(id){$('decisionForm').elements.id.value=id;$('dlg').showModal()}});
$('q')?.addEventListener('input',render);$('st')?.addEventListener('change',render);
const here=location.pathname.split('/').pop()||'index.jsp';document.querySelector(`nav a[href="${here}"]`)?.setAttribute('aria-current','page');
load().then(()=>{const o=new URLSearchParams(location.search).get('offre');if(o&&$('candidateForm'))$('candidateForm').elements.offreId.value=o});
if($('health'))Promise.all([['Candidatures','candidature','/offres'],['Entretiens','entretien','/intervieweurs'],['Intégration','onboarding','/health']].map(([n,s,p])=>api(s,p).then(()=>`${n} : en ligne`,()=>`${n} : indisponible`))).then(r=>$('health').textContent=r.join(', '));

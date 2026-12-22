<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ include file="WEB-INF/head.jspf" %>
<h1>Offres d’emploi</h1>
<div class="layout"><section class="box"><div class="filters"><input id="q" type="search" placeholder="Rechercher un poste ou un département" aria-label="Rechercher"></div><div id="offers"></div></section>
<aside class="box"><h2>Publier une offre</h2><form id="offerForm"><label>Titre<input name="titre" required></label><label>Département<input name="departement" required></label><label>Statut<select name="statut"><option>OUVERTE</option><option>FERMEE</option></select></label><label>Description<textarea name="description"></textarea></label><button>Publier l’offre</button></form></aside></div>
<%@ include file="WEB-INF/foot.jspf" %>

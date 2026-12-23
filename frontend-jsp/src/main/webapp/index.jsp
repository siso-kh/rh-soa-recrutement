<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ include file="WEB-INF/head.jspf" %>
<section class="panel rhonly"><div class="panel-heading"><h1>Pipeline de recrutement</h1><a class="button button-primary" href="offres.jsp">Publier une offre</a></div><div id="pipe"></div></section>
<h2 class="title rhonly">Le recrutement en un regard</h2><div class="stats rhonly" id="stats"></div>
<div class="dash"><section class="panel rhonly"><div class="panel-heading"><h2>Dernières candidatures</h2><a class="pill" href="candidatures.jsp">Voir toutes →</a></div><div id="recent"></div></section>
<section class="panel"><div class="panel-heading"><h2>Prochains entretiens</h2><a class="pill" href="entretiens.jsp">Voir tous →</a></div><div id="upcoming"></div></section></div>
<p class="health" id="health">Vérification des services…</p>
<%@ include file="WEB-INF/foot.jspf" %>

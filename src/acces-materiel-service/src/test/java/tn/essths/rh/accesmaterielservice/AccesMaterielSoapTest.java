package tn.essths.rh.accesmaterielservice;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.xml.ws.Endpoint;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class AccesMaterielSoapTest {

    private static final String ADDRESS = "http://127.0.0.1:18081/ws/acces-materiel";
    private static final String NS = "http://rh.essths.tn/soap/acces-materiel";
    private static Endpoint endpoint;

    @BeforeClass
    public static void startEndpoint() {
        endpoint = Endpoint.publish(ADDRESS, new AccesMaterielServiceImpl());
    }

    @AfterClass
    public static void stopEndpoint() {
        if (endpoint != null && endpoint.isPublished()) {
            endpoint.stop();
        }
    }

    @Test
    public void wsdlIsPublishedWithExpectedOperations() throws Exception {
        String wsdl = readUrl(ADDRESS + "?wsdl");
        assertTrue(wsdl.contains("targetNamespace=\"" + NS + "\""));
        assertTrue(wsdl.contains("operation name=\"creerAcces\""));
        assertTrue(wsdl.contains("operation name=\"attribuerMateriel\""));
        assertTrue(wsdl.contains("operation name=\"revoquerAcces\""));
        assertTrue(wsdl.contains("MaterielIndisponibleFault"));
    }

    @Test
    public void happyPathCreateAssignAndRevoke() throws Exception {
        SoapResult created = postSoap(
            "<acc:creerAcces><candidatureId>AUTO-1</candidatureId><emailPro>auto1@rh.tn</emailPro><role>DEV</role></acc:creerAcces>"
        );
        assertEquals(200, created.status);
        String accesId = extractBetween(created.body, "<return>", "</return>");
        assertNotNull(accesId);
        assertTrue(accesId.startsWith("ACC-"));

        SoapResult assigned = postSoap(
            "<acc:attribuerMateriel><candidatureId>AUTO-1</candidatureId><typeMateriel>PC-PORTABLE</typeMateriel></acc:attribuerMateriel>"
        );
        assertEquals(200, assigned.status);
        String matId = extractBetween(assigned.body, "<return>", "</return>");
        assertNotNull(matId);
        assertTrue(matId.startsWith("MAT-"));

        SoapResult revoked = postSoap(
            "<acc:revoquerAcces><accesId>" + accesId + "</accesId><motif>Automated test cleanup</motif></acc:revoquerAcces>"
        );
        assertEquals(200, revoked.status);
    }

    @Test
    public void repeatedProvisioningRequestsAreIdempotentForSamePayload() throws Exception {
        String request = "<acc:creerAcces><candidatureId>AUTO-RETRY</candidatureId><emailPro>retry@rh.tn</emailPro><role>DEV</role></acc:creerAcces>";
        SoapResult first = postSoap(request);
        SoapResult second = postSoap(request);
        assertEquals(200, first.status);
        assertEquals(200, second.status);
        assertEquals(extractBetween(first.body, "<return>", "</return>"),
                     extractBetween(second.body, "<return>", "</return>"));

        String equipment = "<acc:attribuerMateriel><candidatureId>AUTO-RETRY</candidatureId><typeMateriel>PC-PORTABLE</typeMateriel></acc:attribuerMateriel>";
        SoapResult assigned1 = postSoap(equipment);
        SoapResult assigned2 = postSoap(equipment);
        assertEquals(extractBetween(assigned1.body, "<return>", "</return>"),
                     extractBetween(assigned2.body, "<return>", "</return>"));
    }

    @Test
    public void ruptureTriggersSoapFault() throws Exception {
        SoapResult fault = postSoap(
            "<acc:attribuerMateriel><candidatureId>AUTO-2</candidatureId><typeMateriel>RUPTURE</typeMateriel></acc:attribuerMateriel>"
        );
        assertEquals(500, fault.status);
        assertTrue(fault.body.contains("Fault"));
    }

    private SoapResult postSoap(String innerBody) throws Exception {
        String envelope =
            "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:acc=\"" + NS + "\">"
            + "<soapenv:Header/><soapenv:Body>" + innerBody + "</soapenv:Body></soapenv:Envelope>";
        byte[] payload = envelope.getBytes(StandardCharsets.UTF_8);

        HttpURLConnection conn = (HttpURLConnection) new URL(ADDRESS).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "text/xml; charset=utf-8");
        conn.setRequestProperty("SOAPAction", "\"\"");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }
        int status = conn.getResponseCode();
        InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = readStream(stream);
        return new SoapResult(status, body);
    }

    private static String readUrl(String url) throws Exception {
        try (InputStream is = new URL(url).openStream()) {
            return readStream(is);
        }
    }

    private static String readStream(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static String extractBetween(String text, String start, String end) {
        int i = text.indexOf(start);
        if (i < 0) return null;
        int j = text.indexOf(end, i + start.length());
        if (j < 0) return null;
        return text.substring(i + start.length(), j).trim();
    }

    private static class SoapResult {
        final int status;
        final String body;
        SoapResult(int status, String body) { this.status = status; this.body = body; }
    }
}
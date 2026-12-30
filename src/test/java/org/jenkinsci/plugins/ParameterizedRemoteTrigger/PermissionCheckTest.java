package org.jenkinsci.plugins.ParameterizedRemoteTrigger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.net.URL;

import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.JenkinsRule.WebClient;
import org.jvnet.hudson.test.MockAuthorizationStrategy;

import com.cloudbees.plugins.credentials.CredentialsScope;
import com.cloudbees.plugins.credentials.SystemCredentialsProvider;
import com.cloudbees.plugins.credentials.impl.UsernamePasswordCredentialsImpl;

import hudson.model.FreeStyleProject;
import hudson.model.Item;
import jenkins.model.Jenkins;

@Issue("SECURITY-3768")
public class PermissionCheckTest {

    private static final String PKG = "org.jenkinsci.plugins.ParameterizedRemoteTrigger.";
    private static final String FILL_CREDENTIALS = "descriptorByName/" + PKG
            + "auth2.CredentialsAuth/fillCredentialsItems?credentials=";
    private static final String FILL_CREDS = "descriptorByName/" + PKG + "Auth/fillCredsItems?creds=";
    private static final String FILL_REMOTE = "descriptorByName/" + PKG
            + "RemoteBuildConfiguration/fillRemoteJenkinsNameItems?remoteJenkinsName=";
    private static final String FILL_REMOTE_STEP = "descriptorByName/" + PKG
            + "pipeline.RemoteBuildPipelineStep/fillRemoteJenkinsNameItems?remoteJenkinsName=";

    @Rule
    public JenkinsRule j = new JenkinsRule();

    private FreeStyleProject project;

    @Before
    public void setUp() throws Exception {
        SystemCredentialsProvider.getInstance().getCredentials().add(new UsernamePasswordCredentialsImpl(
                CredentialsScope.GLOBAL, "my-cred-id", "description", "user", "a-long-enough-password"));
        SystemCredentialsProvider.getInstance().save();

        RemoteJenkinsServer server = new RemoteJenkinsServer();
        server.setDisplayName("my-remote");
        server.setAddress("http://localhost:1");
        j.jenkins.getDescriptorByType(RemoteBuildConfiguration.DescriptorImpl.class).setRemoteSites(server);

        project = j.createFreeStyleProject("job");
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        j.jenkins.setAuthorizationStrategy(new MockAuthorizationStrategy()
                .grant(Jenkins.ADMINISTER).everywhere().to("admin")
                .grant(Jenkins.READ, Item.READ).everywhere().to("reader")
                .grant(Jenkins.READ, Item.READ, Item.CONFIGURE).everywhere().to("developer"));
    }

    @Test
    public void readerCannotEnumerate() throws Exception {
        for (String context : new String[] { "", project.getUrl() }) {
            for (String endpoint : new String[] { FILL_CREDENTIALS, FILL_CREDS }) {
                assertFalse(context + endpoint, post("reader", context + endpoint).contains("my-cred-id"));
            }
            for (String endpoint : new String[] { FILL_REMOTE, FILL_REMOTE_STEP }) {
                assertFalse(context + endpoint, post("reader", context + endpoint).contains("my-remote"));
            }
        }
    }

    @Test
    public void readerKeepsCurrentValue() throws Exception {
        assertTrue(post("reader", project.getUrl() + FILL_CREDENTIALS + "current-id").contains("current-id"));
        assertTrue(post("reader", project.getUrl() + FILL_REMOTE + "current-remote").contains("current-remote"));
    }

    @Test
    public void developerCanListOnlyInItem() throws Exception {
        for (String endpoint : new String[] { FILL_CREDENTIALS, FILL_CREDS }) {
            assertTrue(endpoint, post("developer", project.getUrl() + endpoint).contains("my-cred-id"));
            assertFalse(endpoint, post("developer", endpoint).contains("my-cred-id"));
        }
        for (String endpoint : new String[] { FILL_REMOTE, FILL_REMOTE_STEP }) {
            assertTrue(endpoint, post("developer", project.getUrl() + endpoint).contains("my-remote"));
            assertFalse(endpoint, post("developer", endpoint).contains("my-remote"));
        }
    }

    @Test
    public void adminCanListGlobally() throws Exception {
        assertTrue(post("admin", FILL_CREDENTIALS).contains("my-cred-id"));
        assertTrue(post("admin", FILL_REMOTE).contains("my-remote"));
    }

    @Test
    public void endpointsRequirePost() throws Exception {
        String checkAddress = "descriptorByName/" + PKG + "RemoteJenkinsServer/checkAddress?address=http://localhost:1";
        for (String endpoint : new String[] { FILL_CREDENTIALS, FILL_CREDS, FILL_REMOTE, FILL_REMOTE_STEP,
                checkAddress }) {
            try (WebClient wc = j.createWebClient().withThrowExceptionOnFailingStatusCode(false)) {
                wc.login("admin");
                int status = wc.getPage(new URL(j.getURL(), endpoint)).getWebResponse().getStatusCode();
                assertTrue(endpoint + " " + status, status == 404 || status == 405);
            }
        }
    }

    @Test
    public void onlyAdminCanCheckAddress() throws Exception {
        String url = "descriptorByName/" + PKG + "RemoteJenkinsServer/checkAddress?address=http://localhost:1";
        assertTrue(post("admin", url).contains("connection could not be established"));
        assertFalse(post("reader", url).contains("connection could not be established"));
        assertFalse(post("developer", url).contains("connection could not be established"));
    }

    private String post(String user, String relativeUrl) throws Exception {
        try (WebClient wc = j.createWebClient()) {
            wc.login(user);
            WebRequest request = new WebRequest(new URL(j.getURL(), relativeUrl), HttpMethod.POST);
            wc.addCrumb(request);
            org.htmlunit.WebResponse response = wc.getPage(request).getWebResponse();
            assertEquals(200, response.getStatusCode());
            return response.getContentAsString();
        }
    }
}

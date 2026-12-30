package org.jenkinsci.plugins.ParameterizedRemoteTrigger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.jenkinsci.plugins.ParameterizedRemoteTrigger.pipeline.RemoteBuildPipelineStep;
import org.jenkinsci.plugins.structs.describable.DescribableModel;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;

import hudson.model.FreeStyleProject;

@Issue("SECURITY-3800")
public class TokenEncryptionTest {

    private static final String TOKEN = "my-plain-token";

    @Rule
    public JenkinsRule j = new JenkinsRule();

    @Test
    public void tokenIsStoredEncryptedAndSurvivesFormAndReload() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        RemoteBuildConfiguration config = new RemoteBuildConfiguration();
        config.setJob("remote");
        config.setToken("  " + TOKEN + " ");
        project.getBuildersList().add(config);
        project.save();
        assertFalse(project.getConfigFile().asString().contains(TOKEN));

        String form = j.createWebClient().getPage(project, "configure").getWebResponse().getContentAsString();
        assertFalse(form.contains(TOKEN));

        project = j.configRoundtrip(project);
        assertEquals(TOKEN, tokenOf(project));

        project.doReload();
        assertEquals(TOKEN, tokenOf(project));
    }

    @Test
    public void plainTextTokenIsMigrated() throws Exception {
        FreeStyleProject project = load("<token>" + TOKEN + "</token>");
        assertEquals(TOKEN, tokenOf(project));

        project.save();
        String xml = project.getConfigFile().asString();
        assertFalse(xml, xml.contains(TOKEN));
        assertTrue(xml, xml.contains("<secretToken>{"));

        project.doReload();
        assertEquals(TOKEN, tokenOf(project));
    }

    @Test
    public void emptyTokenIsMigrated() throws Exception {
        FreeStyleProject project = load("<token></token>");
        assertEquals("", tokenOf(project));
        assertNull(project.getBuildersList().get(RemoteBuildConfiguration.class).getSecretToken());
    }

    @Test
    public void pipelineStepAcceptsPlainString() throws Exception {
        Map<String, Object> args = new HashMap<>();
        args.put("job", "remote");
        args.put("token", TOKEN);
        DescribableModel<RemoteBuildPipelineStep> model = new DescribableModel<>(RemoteBuildPipelineStep.class);
        RemoteBuildPipelineStep step = model.instantiate(args, null);
        assertEquals(TOKEN, step.getToken());

        // what the snippet generator does
        assertEquals(TOKEN, model.uninstantiate2(step).getArguments().get("token"));

        args.remove("token");
        step = model.instantiate(args, null);
        assertEquals("", step.getToken());
        assertFalse(model.uninstantiate2(step).getArguments().containsKey("token"));
    }

    @Test
    public void buildStepAcceptsPlainString() throws Exception {
        Map<String, Object> args = new HashMap<>();
        args.put("job", "remote");
        args.put("token", TOKEN);
        DescribableModel<RemoteBuildConfiguration> model = new DescribableModel<>(RemoteBuildConfiguration.class);
        assertEquals(TOKEN, model.instantiate(args, null).getToken());
    }

    private FreeStyleProject load(String tokenXml) throws Exception {
        String cls = RemoteBuildConfiguration.class.getName();
        String xml = "<project><builders><" + cls + "><job>remote</job>" + tokenXml + "</" + cls
                + "></builders></project>";
        return (FreeStyleProject) j.jenkins.createProjectFromXML("old",
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static String tokenOf(FreeStyleProject project) {
        return project.getBuildersList().get(RemoteBuildConfiguration.class).getToken();
    }
}

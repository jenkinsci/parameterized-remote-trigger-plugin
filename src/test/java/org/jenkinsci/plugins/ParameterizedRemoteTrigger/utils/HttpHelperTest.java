package org.jenkinsci.plugins.ParameterizedRemoteTrigger.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jenkinsci.plugins.ParameterizedRemoteTrigger.BuildContext;
import org.jenkinsci.plugins.ParameterizedRemoteTrigger.RemoteJenkinsServer;
import org.junit.Test;
import org.jvnet.hudson.test.WithoutJenkins;

public class HttpHelperTest {

	@Test
	@WithoutJenkins
	public void suppliedParametersSelectBuildWithParametersWhenRemoteJobHasNone() throws Exception {
		String url = HttpHelper.buildTriggerUrl(
				"saas-prompt-pdp-api-test", "", false, parameters("ORG_NAME", "insight-r01-vrf"), context());

		assertTrue(url, url.contains("/job/saas-prompt-pdp-api-test/buildWithParameters"));
	}

	@Test
	@WithoutJenkins
	public void noParametersKeepsPlainBuildUrl() throws Exception {
		String url = HttpHelper.buildTriggerUrl(
				"saas-prompt-pdp-api-test", "", false, Collections.<String, String>emptyMap(), context());

		assertTrue(url, url.contains("/job/saas-prompt-pdp-api-test/build?"));
		assertFalse(url, url.contains("buildWithParameters"));
	}

	private static Map<String, String> parameters(String name, String value) {
		Map<String, String> parameters = new LinkedHashMap<String, String>();
		parameters.put(name, value);
		return parameters;
	}

	private static BuildContext context() {
		RemoteJenkinsServer server = new RemoteJenkinsServer();
		server.setAddress("https://saf.example");
		return new BuildContext(new PrintStream(new ByteArrayOutputStream()), server, "deploy");
	}
}

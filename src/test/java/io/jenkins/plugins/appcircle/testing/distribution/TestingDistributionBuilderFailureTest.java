package io.jenkins.plugins.appcircle.testing.distribution;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import hudson.AbortException;
import hudson.EnvVars;
import hudson.FilePath;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.util.StreamTaskListener;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;

public class TestingDistributionBuilderFailureTest {

    private static final String INVALID_EXTENSION_MESSAGE = "Invalid file extension: app.txt";

    @Rule
    public JenkinsRule j = new JenkinsRule();

    private static TestingDistributionBuilder invalidExtensionBuilder() {
        return new TestingDistributionBuilder("my-pat", "app.txt", "Example Profile", false, "Test message");
    }

    @Test
    public void performThrowsAbortExceptionWhenValidationFails() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        FreeStyleBuild run = j.buildAndAssertSuccess(project);
        FilePath workspace = j.jenkins.getRootPath();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamTaskListener listener = new StreamTaskListener(out, StandardCharsets.UTF_8);

        AbortException thrown = assertThrows(AbortException.class, () -> invalidExtensionBuilder()
                .perform(run, workspace, new EnvVars(), j.jenkins.createLauncher(listener), listener));

        assertTrue(thrown.getMessage(), thrown.getMessage().contains(INVALID_EXTENSION_MESSAGE));
    }

    @Test
    public void freestyleBuildFailsWithErrorLineWhenValidationFails() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        project.getBuildersList().add(invalidExtensionBuilder());

        FreeStyleBuild build = j.buildAndAssertStatus(Result.FAILURE, project);

        j.assertLogContains("ERROR: " + INVALID_EXTENSION_MESSAGE, build);
    }

    @Test
    public void performThrowsAbortExceptionForInvalidUriAndInterruptedExceptionWhenInterrupted() throws Exception {
        FreeStyleProject project = j.createFreeStyleProject();
        FreeStyleBuild run = j.buildAndAssertSuccess(project);
        FilePath workspace = j.jenkins.getRootPath();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamTaskListener listener = new StreamTaskListener(out, StandardCharsets.UTF_8);

        TestingDistributionBuilder invalidUri =
                new TestingDistributionBuilder("my-pat", "app.apk", "Example Profile", false, "Test message");
        invalidUri.setAuthEndpoint("http://bad host");
        invalidUri.setApiEndpoint("http://bad host");
        AbortException uriFailure = assertThrows(
                AbortException.class,
                () -> invalidUri.perform(run, workspace, new EnvVars(), j.jenkins.createLauncher(listener), listener));
        assertTrue(uriFailure.getMessage(), uriFailure.getMessage().startsWith("Invalid URI:"));

        TestingDistributionBuilder unreachable =
                new TestingDistributionBuilder("my-pat", "app.apk", "Example Profile", false, "Test message");
        unreachable.setAuthEndpoint("http://127.0.0.1:1");
        unreachable.setApiEndpoint("http://127.0.0.1:1");
        try {
            Thread.currentThread().interrupt();
            assertThrows(
                    InterruptedException.class,
                    () -> unreachable.perform(
                            run, workspace, new EnvVars(), j.jenkins.createLauncher(listener), listener));
        } finally {
            Thread.interrupted();
        }
    }
}

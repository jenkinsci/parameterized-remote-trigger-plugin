package org.jenkinsci.plugins.ParameterizedRemoteTrigger.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

import com.cloudbees.plugins.credentials.CredentialsProvider;
import com.cloudbees.plugins.credentials.common.StandardUsernameCredentials;
import com.cloudbees.plugins.credentials.common.StandardUsernameListBoxModel;
import com.cloudbees.plugins.credentials.common.UsernamePasswordCredentials;
import com.cloudbees.plugins.credentials.domains.DomainRequirement;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import hudson.model.Item;
import hudson.security.ACL;
import hudson.util.ListBoxModel;
import jenkins.model.Jenkins;

@Restricted(NoExternalUse.class)
public class CredentialsListBoxUtils {

    private CredentialsListBoxUtils() {
    }

    /**
     * Lists the username/password credentials available in the given context. Users who are not allowed to see
     * credentials IDs only get back the value which is already configured.
     *
     * @param item
     *            the item being configured, null if outside of an item (e.g. global configuration).
     * @param currentValue
     *            the currently configured credentials ID.
     * @return the options to select from.
     */
    public static ListBoxModel fillUsernamePasswordItems(@CheckForNull Item item, @CheckForNull String currentValue) {
        StandardUsernameListBoxModel model = new StandardUsernameListBoxModel();
        if (!canListCredentials(item)) {
            if (currentValue != null && !currentValue.isEmpty()) {
                model.includeCurrentValue(currentValue);
            }
            return model;
        }

        List<StandardUsernameCredentials> usernamePasswordCredentials = new ArrayList<>();
        // since we only care about 'UsernamePasswordCredentials' objects, lets seek those out and ignore the rest.
        for (StandardUsernameCredentials c : CredentialsProvider.lookupCredentials(
                StandardUsernameCredentials.class, item, ACL.SYSTEM, Collections.<DomainRequirement> emptyList())) {
            if (c instanceof UsernamePasswordCredentials) {
                usernamePasswordCredentials.add(c);
            }
        }
        model.withAll(usernamePasswordCredentials);
        return model;
    }

    private static boolean canListCredentials(@CheckForNull Item item) {
        if (item == null) {
            return Jenkins.get().hasPermission(Jenkins.ADMINISTER);
        }
        return item.hasPermission(Item.EXTENDED_READ) || item.hasPermission(CredentialsProvider.USE_ITEM);
    }
}

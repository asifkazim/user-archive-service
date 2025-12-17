package com.asif.userarchiveservice.util;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import javax.naming.Name;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@UtilityClass
public class ArchiveUtils {
    public static String decryptPhrase(String encryptedPhrase) {
        String phrase = "";
        try {
//            phrase = Decryption.decrypt(encryptedPhrase);
            phrase = "";
        } catch (Exception e) {
            log.debug("Error while decrypting password: "
                    + e);
        }
        return phrase;
    }

    public static Name swapOu(Name dn, String sourceOu, String targetOu) {
        try {
            LdapName name = (dn instanceof LdapName) ? (LdapName) dn : new LdapName(dn.toString());
            List<Rdn> rdns = new ArrayList<>(name.getRdns());
            for (int i = rdns.size() - 1; i >= 0; i--) {
                Rdn r = rdns.get(i);
                if ("ou".equalsIgnoreCase(r.getType()) && sourceOu.equalsIgnoreCase(String.valueOf(r.getValue()))) {
                    rdns.set(i, new Rdn("ou", targetOu));
                    return new LdapName(rdns);
                }
            }
            return null;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to swap 0U in DN " + dn, e);
        }
    }

    public static boolean containsOu(Name dn, String ou) {
        String src = dn.toString().toLowerCase();
        return src.contains(",ou=" + ou.toLowerCase());
    }
}
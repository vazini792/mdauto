package com.mdauto;

import android.content.Context;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * v21 package-install fix.
 *
 * Repository .deb files carry payload paths under
 * ./data/data/com.termux/files/usr/... while this app's prefix is
 * /data/data/com.mdauto/files/usr, so the real dpkg failed with
 * "unable to stat './data/data/com.termux': Permission denied".
 * com.termux and com.mdauto are both 10 characters, so every path,
 * maintainer script, symlink target and embedded binary string can
 * be rewritten same-length to com.mdauto.
 *
 * Mechanism: bin/dpkg becomes a small wrapper script and the real
 * dpkg ELF is diverted to bin/dpkg.real with a local dpkg diversion,
 * so a future dpkg package upgrade installs its ELF to dpkg.real and
 * never overwrites the wrapper. The wrapper rewrites any .deb
 * argument through libexec/mdauto-rewrite-deb (extract with
 * dpkg-deb -R, rename com.termux path components, retarget symlinks,
 * same-length replace com.termux in file contents including
 * maintainer scripts and binaries, refresh md5sums, rebuild with
 * dpkg-deb -b) and then runs the real dpkg with the rewritten file.
 * Non-.deb dpkg operations (configure, remove, query, ...) pass
 * straight through untouched. apt/pkg reach dpkg through
 * $PREFIX/bin/dpkg, so they are covered without wrapping them.
 *
 * ensure() runs on every terminal launch, is idempotent, and
 * self-repairs: a wrapper overwritten by an ELF is re-diverted, a
 * missing dpkg.real is restored from the bootstrap asset, and
 * visible branding in motd/pkg messages is re-scrubbed after
 * package upgrades restore it. Terminal home and installed data are
 * never touched.
 *
 * v22: some repository packages (libcompiler-rt 21.1.8-3) ship
 * maintainer scripts with mode 0644 in the .deb. dpkg tolerates
 * that when installing the original file, but dpkg-deb -b refuses
 * to rebuild it ("maintainer script 'postinst' has bad permissions
 * 644"), adaptation failed, and the unadapted original then failed
 * on its com.termux payload paths. The adapter now normalizes
 * control-script permissions to 0755 (and known control metadata
 * to 0644, DEBIAN to 0755) before rebuilding, rewrites file
 * contents in place so inode/hardlinks/mode (including
 * setuid/setgid/sticky) are preserved, verifies no com.termux
 * remains in names, symlink targets or contents, and the wrapper
 * never falls back to an unadapted .deb: adaptation failure aborts
 * with a clear MDAuto error before dpkg unpacks anything.
 */
public final class TerminalV21 {
    private static final String TAG = "MDAutoV22";
    private static final String MARKER = "MDAuto dpkg wrapper v22";

    private TerminalV21() { }

    private static final String WRAPPER =
            "#!/data/data/com.mdauto/files/usr/bin/bash\n"
            + "# " + MARKER + ": rewrites repository .deb payload\n"
            + "# paths (com.termux) to this app's prefix (com.mdauto,\n"
            + "# same length) before running the real dpkg, which is\n"
            + "# diverted to dpkg.real so package upgrades keep this\n"
            + "# wrapper in place. All other dpkg work passes through.\n"
            + "PREFIX=\"${PREFIX:-/data/data/com.mdauto/files/usr}\"\n"
            + "REAL=\"$PREFIX/bin/dpkg.real\"\n"
            + "HELPER=\"$PREFIX/libexec/mdauto-rewrite-deb\"\n"
            + "if [ ! -x \"$REAL\" ]; then\n"
            + "  echo \"dpkg: real dpkg (dpkg.real) is missing; reopen the terminal to repair\" >&2\n"
            + "  exit 127\n"
            + "fi\n"
            + "recursive=0\n"
            + "install_action=0\n"
            + "for a in \"$@\"; do\n"
            + "  case \"$a\" in\n"
            + "    --recursive) recursive=1 ;;\n"
            + "    --install|--unpack) install_action=1 ;;\n"
            + "    --*) ;;\n"
            + "    -*R*) recursive=1 ;;\n"
            + "    -*i*) install_action=1 ;;\n"
            + "  esac\n"
            + "done\n"
            + "args=()\n"
            + "rewritten=()\n"
            + "tmpdirs=()\n"
            + "for a in \"$@\"; do\n"
            + "  if [ -f \"$a\" ]; then\n"
            + "    case \"$a\" in\n"
            + "      *.deb)\n"
            + "        if [ ! -x \"$HELPER\" ]; then\n"
            + "          echo \"MDAuto: .deb adapter ($HELPER) is missing; aborting, reopen the terminal to repair\" >&2\n"
            + "          exit 1\n"
            + "        fi\n"
            + "        out=\"$(\"$HELPER\" \"$a\")\"\n"
            + "        if [ $? -ne 0 ] || [ -z \"$out\" ]; then\n"
            + "          echo \"MDAuto: could not adapt $a for this prefix; aborting before unpack (the original package was NOT installed)\" >&2\n"
            + "          exit 1\n"
            + "        fi\n"
            + "        if [ \"$out\" != \"$a\" ]; then rewritten+=(\"$out\"); fi\n"
            + "        args+=(\"$out\")\n"
            + "        continue\n"
            + "        ;;\n"
            + "    esac\n"
            + "  fi\n"
            + "  if [ \"$recursive\" = 1 ] && [ -d \"$a\" ]; then\n"
            + "    if [ ! -x \"$HELPER\" ]; then\n"
            + "      echo \"MDAuto: .deb adapter ($HELPER) is missing; aborting, reopen the terminal to repair\" >&2\n"
            + "      exit 1\n"
            + "    fi\n"
            + "    tmpd=\"$(mktemp -d \"$PREFIX/tmp/mdauto-debs.XXXXXX\")\"\n"
            + "    if [ -z \"$tmpd\" ] || [ ! -d \"$tmpd\" ]; then\n"
            + "      echo \"MDAuto: could not create a temporary directory to adapt packages in $a; aborting\" >&2\n"
            + "      exit 1\n"
            + "    fi\n"
            + "    tmpdirs+=(\"$tmpd\")\n"
            + "    while IFS= read -r -d '' deb; do\n"
            + "      rel=\"${deb#$a/}\"\n"
            + "      mkdir -p \"$tmpd/$(dirname \"$rel\")\"\n"
            + "      out=\"$(\"$HELPER\" \"$deb\")\"\n"
            + "      if [ $? -ne 0 ] || [ -z \"$out\" ]; then\n"
            + "        echo \"MDAuto: could not adapt $deb for this prefix; aborting before unpack (the original package was NOT installed)\" >&2\n"
            + "        for d in \"${tmpdirs[@]}\"; do rm -rf \"$d\"; done\n"
            + "        exit 1\n"
            + "      fi\n"
            + "      if ! cp \"$out\" \"$tmpd/$rel\"; then\n"
            + "        echo \"MDAuto: could not stage adapted package $deb; aborting\" >&2\n"
            + "        for d in \"${tmpdirs[@]}\"; do rm -rf \"$d\"; done\n"
            + "        exit 1\n"
            + "      fi\n"
            + "    done < <(find \"$a\" -name '*.deb' -print0)\n"
            + "    args+=(\"$tmpd\")\n"
            + "    continue\n"
            + "  fi\n"
            + "  args+=(\"$a\")\n"
            + "done\n"
            + "\"$REAL\" \"${args[@]}\"\n"
            + "status=$?\n"
            + "if [ \"$install_action\" = 1 ] && [ \"$status\" = 0 ]; then\n"
            + "  for f in \"${rewritten[@]}\"; do rm -f \"$f\"; done\n"
            + "fi\n"
            + "for d in \"${tmpdirs[@]}\"; do rm -rf \"$d\"; done\n"
            + "exit \"$status\"\n";

    private static final String HELPER =
            "#!/data/data/com.mdauto/files/usr/bin/bash\n"
            + "# MDAuto .deb adapter v22: prints the path dpkg should\n"
            + "# use. Repository packages embed com.termux payload\n"
            + "# paths; this app's prefix is com.mdauto (same length),\n"
            + "# so paths, maintainer scripts, symlink targets and\n"
            + "# binary strings are rewritten same-length and the\n"
            + "# package is rebuilt with dpkg-deb. Diagnostics go to\n"
            + "# stderr; stdout is only the resulting path.\n"
            + "# v22: maintainer/control scripts are normalized to\n"
            + "# 0755 before rebuilding (some packages ship them 0644,\n"
            + "# which dpkg-deb -b rejects), contents are rewritten in\n"
            + "# place preserving inode/hardlinks/mode, and any failure\n"
            + "# exits non-zero so the wrapper aborts instead of ever\n"
            + "# installing the unadapted original.\n"
            + "set -u\n"
            + "PREFIX=\"${PREFIX:-/data/data/com.mdauto/files/usr}\"\n"
            + "src=\"${1:-}\"\n"
            + "if [ -z \"$src\" ] || [ ! -f \"$src\" ]; then\n"
            + "  echo \"mdauto-rewrite-deb: no such file: $src\" >&2\n"
            + "  exit 1\n"
            + "fi\n"
            + "cache_dir=\"$PREFIX/var/cache/mdauto-debs\"\n"
            + "mkdir -p \"$cache_dir\" \"$PREFIX/tmp\" || exit 1\n"
            + "base=\"$(basename \"$src\")\"\n"
            + "out=\"$cache_dir/$base\"\n"
            + "cache_ok() {\n"
            + "  [ -s \"$out\" ] && [ \"$out\" -nt \"$src\" ] \\\n"
            + "    && ! dpkg-deb -c \"$out\" 2>/dev/null | grep -q 'com\\.termux'\n"
            + "}\n"
            + "if cache_ok; then\n"
            + "  echo \"$out\"\n"
            + "  exit 0\n"
            + "fi\n"
            + "exec 9>\"$cache_dir/.lock-$base\"\n"
            + "flock 9 2>/dev/null || true\n"
            + "if cache_ok; then\n"
            + "  echo \"$out\"\n"
            + "  exit 0\n"
            + "fi\n"
            + "rm -f \"$out\"\n"
            + "tmp=\"$(mktemp -d \"$PREFIX/tmp/mdauto-deb.XXXXXX\")\" || exit 1\n"
            + "trap 'rm -rf \"$tmp\"' EXIT\n"
            + "umask 000\n"
            + "if ! dpkg-deb -R \"$src\" \"$tmp/root\" 2>\"$tmp/err\"; then\n"
            + "  cat \"$tmp/err\" >&2\n"
            + "  echo \"MDAuto: could not unpack $base for adaptation\" >&2\n"
            + "  exit 1\n"
            + "fi\n"
            + "needs=0\n"
            + "if [ -n \"$(find \"$tmp/root\" -name '*com.termux*' -print -quit)\" ]; then needs=1; fi\n"
            + "if [ \"$needs\" = 0 ] && find \"$tmp/root\" -type f -print0 | xargs -0 -r grep -q 'com\\.termux' 2>/dev/null; then needs=1; fi\n"
            + "if [ \"$needs\" = 0 ]; then\n"
            + "  while IFS= read -r -d '' link; do\n"
            + "    case \"$(readlink \"$link\")\" in *com.termux*) needs=1 ;; esac\n"
            + "  done < <(find \"$tmp/root\" -type l -print0)\n"
            + "fi\n"
            + "if [ \"$needs\" = 0 ]; then\n"
            + "  echo \"$src\"\n"
            + "  exit 0\n"
            + "fi\n"
            + "echo \"MDAuto: adapting $base to this app's prefix...\" >&2\n"
            + "find \"$tmp/root\" -type d ! -perm -u+w -print0 > \"$tmp/rodirs\"\n"
            + "find \"$tmp/root\" -type d -exec chmod u+w {} + 2>/dev/null || true\n"
            + "while IFS= read -r -d '' p; do\n"
            + "  dir=\"$(dirname \"$p\")\"\n"
            + "  name=\"$(basename \"$p\")\"\n"
            + "  new=\"$(printf %s \"$name\" | sed 's/com\\.termux/com.mdauto/g')\"\n"
            + "  if [ \"$name\" != \"$new\" ]; then\n"
            + "    if [ -e \"$dir/$new\" ] || [ -L \"$dir/$new\" ]; then\n"
            + "      echo \"MDAuto: adapting $base would overwrite existing $dir/$new; aborting\" >&2\n"
            + "      exit 1\n"
            + "    fi\n"
            + "    if ! mv \"$p\" \"$dir/$new\"; then\n"
            + "      echo \"MDAuto: could not rename $p while adapting $base\" >&2\n"
            + "      exit 1\n"
            + "    fi\n"
            + "  fi\n"
            + "done < <(find \"$tmp/root\" -depth -name '*com.termux*' -print0)\n"
            + "while IFS= read -r -d '' link; do\n"
            + "  target=\"$(readlink \"$link\")\"\n"
            + "  case \"$target\" in\n"
            + "    *com.termux*)\n"
            + "      if ! ln -sfn \"$(printf %s \"$target\" | sed 's/com\\.termux/com.mdauto/g')\" \"$link\"; then\n"
            + "        echo \"MDAuto: could not retarget symlink $link while adapting $base\" >&2\n"
            + "        exit 1\n"
            + "      fi\n"
            + "      ;;\n"
            + "  esac\n"
            + "done < <(find \"$tmp/root\" -type l -print0)\n"
            + ": > \"$tmp/unreadable\"\n"
            + "while IFS= read -r -d '' f; do\n"
            + "  printf '%s\\0%s\\0' \"$(stat -c %a \"$f\" 2>/dev/null || echo 644)\" \"$f\" >> \"$tmp/unreadable\"\n"
            + "  chmod u+r \"$f\" 2>/dev/null || true\n"
            + "done < <(find \"$tmp/root\" -type f ! -perm -u+r -print0)\n"
            + "while IFS= read -r -d '' f; do\n"
            + "  mode=\"$(stat -c %a \"$f\" 2>/dev/null || echo 644)\"\n"
            + "  if ! sed 's/com\\.termux/com.mdauto/g' \"$f\" > \"$tmp/rewrite.tmp\"; then\n"
            + "    echo \"MDAuto: could not rewrite $f while adapting $base\" >&2\n"
            + "    exit 1\n"
            + "  fi\n"
            + "  chmod u+w \"$f\" 2>/dev/null || true\n"
            + "  if ! cat \"$tmp/rewrite.tmp\" > \"$f\"; then\n"
            + "    echo \"MDAuto: could not write back $f while adapting $base\" >&2\n"
            + "    exit 1\n"
            + "  fi\n"
            + "  chmod \"$mode\" \"$f\" 2>/dev/null || true\n"
            + "done < <(find \"$tmp/root\" -type f -print0 | xargs -0 -r grep -lZ 'com\\.termux' 2>/dev/null)\n"
            + "if [ -f \"$tmp/root/DEBIAN/md5sums\" ]; then\n"
            + "  : > \"$tmp/md5new\"\n"
            + "  while read -r hash path; do\n"
            + "    clean=\"${path#\\*}\"\n"
            + "    clean=\"${clean#./}\"\n"
            + "    if [ -f \"$tmp/root/$clean\" ]; then\n"
            + "      hash=\"$(md5sum \"$tmp/root/$clean\" | cut -d' ' -f1)\"\n"
            + "    fi\n"
            + "    printf '%s  %s\\n' \"$hash\" \"$path\" >> \"$tmp/md5new\"\n"
            + "  done < \"$tmp/root/DEBIAN/md5sums\"\n"
            + "  mv \"$tmp/md5new\" \"$tmp/root/DEBIAN/md5sums\"\n"
            + "fi\n"
            + "if [ -n \"$(find \"$tmp/root\" -name '*com.termux*' -print -quit)\" ]; then\n"
            + "  echo \"MDAuto: $base still contains com.termux paths after adaptation; aborting\" >&2\n"
            + "  exit 1\n"
            + "fi\n"
            + "if find \"$tmp/root\" -type f -print0 | xargs -0 -r grep -q 'com\\.termux' 2>/dev/null; then\n"
            + "  echo \"MDAuto: $base still contains com.termux contents after adaptation; aborting\" >&2\n"
            + "  exit 1\n"
            + "fi\n"
            + "while IFS= read -r -d '' link; do\n"
            + "  case \"$(readlink \"$link\")\" in\n"
            + "    *com.termux*)\n"
            + "      echo \"MDAuto: $base still contains a com.termux symlink target after adaptation; aborting\" >&2\n"
            + "      exit 1\n"
            + "      ;;\n"
            + "  esac\n"
            + "done < <(find \"$tmp/root\" -type l -print0)\n"
            + "while IFS= read -r -d '' mode && IFS= read -r -d '' f; do\n"
            + "  chmod \"$mode\" \"$f\" 2>/dev/null || true\n"
            + "done < \"$tmp/unreadable\"\n"
            + "if [ -d \"$tmp/root/DEBIAN\" ]; then\n"
            + "  chmod 755 \"$tmp/root/DEBIAN\" 2>/dev/null || true\n"
            + "  for s in postinst preinst prerm postrm config triggers; do\n"
            + "    if [ -f \"$tmp/root/DEBIAN/$s\" ]; then\n"
            + "      if ! chmod 755 \"$tmp/root/DEBIAN/$s\"; then\n"
            + "        echo \"MDAuto: could not make control script $s executable while adapting $base\" >&2\n"
            + "        exit 1\n"
            + "      fi\n"
            + "    fi\n"
            + "  done\n"
            + "  for f in \"$tmp/root/DEBIAN\"/*; do\n"
            + "    [ -f \"$f\" ] || continue\n"
            + "    case \"$(basename \"$f\")\" in\n"
            + "      control|conffiles|md5sums|shlibs|symbols|templates)\n"
            + "        chmod 644 \"$f\" 2>/dev/null || true\n"
            + "        ;;\n"
            + "      postinst|preinst|prerm|postrm|config|triggers)\n"
            + "        ;;\n"
            + "      *)\n"
            + "        if [ \"$(head -c 2 \"$f\" 2>/dev/null)\" = '#!' ]; then\n"
            + "          chmod 755 \"$f\" 2>/dev/null || true\n"
            + "        fi\n"
            + "        ;;\n"
            + "    esac\n"
            + "  done\n"
            + "fi\n"
            + "while IFS= read -r -d '' d; do\n"
            + "  d=\"$(printf %s \"$d\" | sed 's/com\\.termux/com.mdauto/g')\"\n"
            + "  chmod a-w \"$d\" 2>/dev/null || true\n"
            + "done < \"$tmp/rodirs\"\n"
            + "out_tmp=\"$cache_dir/.tmp-$base-$$\"\n"
            + "rm -f \"$out_tmp\"\n"
            + "if ! dpkg-deb --root-owner-group -b \"$tmp/root\" \"$out_tmp\" >\"$tmp/build.log\" 2>&1; then\n"
            + "  if ! dpkg-deb -b \"$tmp/root\" \"$out_tmp\" >>\"$tmp/build.log\" 2>&1; then\n"
            + "    cat \"$tmp/build.log\" >&2\n"
            + "    echo \"MDAuto: could not rebuild adapted $base\" >&2\n"
            + "    rm -f \"$out_tmp\"\n"
            + "    exit 1\n"
            + "  fi\n"
            + "fi\n"
            + "chmod 644 \"$out_tmp\"\n"
            + "if dpkg-deb -c \"$out_tmp\" 2>/dev/null | grep -q 'com\\.termux'; then\n"
            + "  echo \"MDAuto: adapted $base still contains com.termux paths; aborting\" >&2\n"
            + "  rm -f \"$out_tmp\"\n"
            + "  exit 1\n"
            + "fi\n"
            + "mv \"$out_tmp\" \"$out\"\n"
            + "touch \"$out\"\n"
            + "echo \"$out\"\n";

    private static final String MOTD =
            "Welcome to MDAuto terminal!\n"
            + "\n"
            + "Working with packages:\n"
            + "\n"
            + " - Search:  pkg search <query>\n"
            + " - Install: pkg install <package>\n"
            + " - Upgrade: pkg upgrade\n"
            + "\n"
            + "For fixing any repository issues,\n"
            + "try 'mdauto-change-repo' command.\n";

    private static final String MOTD_SH =
            "#!/data/data/com.mdauto/files/usr/bin/bash\n"
            + "echo\n"
            + "echo -e \"\\e[1mWelcome to MDAuto terminal!\\e[0m\"\n"
            + "echo\n"
            + "echo -e \"\\e[1mWorking with packages:\\e[0m\"\n"
            + "echo -e \"Search:  pkg search <query>\"\n"
            + "echo -e \"Install: pkg install <package>\"\n"
            + "echo -e \"Upgrade: pkg upgrade\"\n"
            + "echo\n"
            + "echo \"For fixing any repository issues,\"\n"
            + "echo \"try 'mdauto-change-repo' command.\"\n";

    private static final String CHANGE_REPO =
            "#!/data/data/com.mdauto/files/usr/bin/bash\n"
            + "# MDAuto name for the repository selector.\n"
            + "exec \"/data/data/com.mdauto/files/usr/bin/termux-change-repo\" \"$@\"\n";

    public static synchronized void ensure(Context ctx, String prefixPath,
                                           String homePath) {
        try {
            File prefix = new File(prefixPath);
            if (!new File(prefix, "bin/bash").isFile()) return;
            new File(prefix, "var/cache/mdauto-debs").mkdirs();
            new File(prefix, "tmp").mkdirs();

            writeIfDifferent(new File(prefix, "libexec/mdauto-rewrite-deb"),
                    HELPER, 0700);
            ensureDpkg(ctx, prefix, prefixPath, homePath);
            scrubBranding(prefix);

            File marker = new File(prefix, "etc/.mdauto-pkgfix-v21");
            if (!marker.isFile()) {
                repairConfigPaths(prefix);
                writeIfDifferent(marker, "v21\n", 0600);
            }
            // v22: wrapper/helper above are rewritten in place on
            // every launch when they differ, so an existing v21
            // install picks up the fixed adapter without touching
            // home or installed packages. Drop adapted .deb files
            // cached by the old adapter once, so nothing stale is
            // reused; apt re-downloads/re-adapts as needed.
            File marker22 = new File(prefix, "etc/.mdauto-pkgfix-v22");
            if (!marker22.isFile()) {
                File cache = new File(prefix, "var/cache/mdauto-debs");
                File[] cached = cache.listFiles();
                if (cached != null) {
                    for (File f : cached) {
                        if (f.isFile()) f.delete();
                    }
                }
                repairConfigPaths(prefix);
                writeIfDifferent(marker22, "v22\n", 0600);
            }
        } catch (Throwable t) {
            Log.w(TAG, "package fix migration failed", t);
        }
    }

    private static void ensureDpkg(Context ctx, File prefix,
                                   String prefixPath, String homePath)
            throws Exception {
        File bin = new File(prefix, "bin");
        File dpkg = new File(bin, "dpkg");
        File real = new File(bin, "dpkg.real");
        String dpkgPath = prefixPath + "/bin/dpkg";
        String realPath = prefixPath + "/bin/dpkg.real";
        boolean diverted = diversionPresent(prefix, dpkgPath, realPath);

        if (isElf(dpkg)) {
            // Real dpkg is in the wrapper's place: first migration,
            // or a package upgrade overwrote the wrapper.
            boolean moved = false;
            if (!diverted) {
                moved = runDivert(prefix, prefixPath, homePath,
                        true, realPath, dpkgPath)
                        && isElf(real) && !dpkg.exists();
                if (moved) diverted = true;
            }
            if (!moved) {
                if (real.exists()) real.delete();
                moved = dpkg.renameTo(real);
            }
            if (!moved) {
                Log.w(TAG, "could not move real dpkg aside");
                return;
            }
        }
        if (!isElf(real)) {
            // Wrapper present but real dpkg lost: restore the ELF
            // from the shipped bootstrap asset.
            if (!restoreFromBootstrap(ctx, real)) {
                Log.w(TAG, "dpkg.real missing and restore failed");
                return;
            }
        }
        if (!diverted) {
            boolean ok = runDivert(prefix, prefixPath, homePath,
                    false, realPath, dpkgPath);
            if (!ok) appendDiversion(prefix, dpkgPath, realPath);
        }
        writeIfDifferent(dpkg, WRAPPER, 0700);
        chmod(real, 0700);
    }

    private static boolean diversionPresent(File prefix, String dpkgPath,
                                            String realPath) {
        String content = readText(new File(prefix,
                "var/lib/dpkg/diversions"));
        return content != null
                && content.contains(dpkgPath + "\n" + realPath + "\n");
    }

    private static void appendDiversion(File prefix, String dpkgPath,
                                        String realPath) throws IOException {
        File file = new File(prefix, "var/lib/dpkg/diversions");
        file.getParentFile().mkdirs();
        String existing = readText(file);
        if (existing != null && existing.contains(
                dpkgPath + "\n" + realPath + "\n")) return;
        FileOutputStream out = new FileOutputStream(file, true);
        try {
            if (existing != null && !existing.isEmpty()
                    && !existing.endsWith("\n")) out.write('\n');
            out.write((dpkgPath + "\n" + realPath + "\n:\n")
                    .getBytes("UTF-8"));
        } finally {
            out.close();
        }
    }

    private static boolean runDivert(File prefix, String prefixPath,
                                     String homePath, boolean rename,
                                     String realPath, String dpkgPath) {
        File divert = new File(prefix, "bin/dpkg-divert");
        if (!divert.isFile()) return false;
        try {
            java.util.List<String> cmd = new java.util.ArrayList<>();
            cmd.add(divert.getAbsolutePath());
            cmd.add("--local");
            cmd.add("--add");
            if (rename) cmd.add("--rename");
            cmd.add("--divert");
            cmd.add(realPath);
            cmd.add(dpkgPath);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.environment().put("PREFIX", prefixPath);
            pb.environment().put("HOME", homePath);
            pb.environment().put("TMPDIR", prefixPath + "/tmp");
            pb.environment().put("LD_LIBRARY_PATH", prefixPath + "/lib");
            pb.environment().put("PATH",
                    prefixPath + "/bin:/system/bin");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            ByteArrayOutputStream sink = new ByteArrayOutputStream();
            InputStream in = process.getInputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) sink.write(buf, 0, n);
            int code = process.waitFor();
            if (code != 0) {
                Log.w(TAG, "dpkg-divert exited " + code + ": "
                        + sink.toString("UTF-8"));
            }
            return code == 0;
        } catch (Exception e) {
            Log.w(TAG, "dpkg-divert failed", e);
            return false;
        }
    }

    private static boolean restoreFromBootstrap(Context ctx, File real) {
        String asset = "bootstrap-arm64-v8a.zip";
        if (Build.SUPPORTED_ABIS != null) {
            for (String abi : Build.SUPPORTED_ABIS) {
                if (abi != null && (abi.equals("arm64-v8a")
                        || abi.equals("armeabi-v7a")
                        || abi.equals("x86_64") || abi.equals("x86"))) {
                    asset = "bootstrap-" + abi + ".zip";
                    break;
                }
            }
        }
        File cached = new File(ctx.getCacheDir(), asset);
        try {
            if (!cached.isFile()) {
                InputStream in = ctx.getAssets().open(asset);
                FileOutputStream out = new FileOutputStream(cached);
                try {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                } finally {
                    out.close();
                    in.close();
                }
            }
            ZipFile zip = new ZipFile(cached);
            try {
                ZipEntry entry = zip.getEntry("bin/dpkg");
                if (entry == null) return false;
                InputStream in = zip.getInputStream(entry);
                File tmp = new File(real.getParentFile(), "dpkg.real.tmp");
                FileOutputStream out = new FileOutputStream(tmp);
                try {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                } finally {
                    out.close();
                    in.close();
                }
                if (real.exists()) real.delete();
                if (!tmp.renameTo(real)) return false;
                chmod(real, 0700);
                return isElf(real);
            } finally {
                zip.close();
            }
        } catch (Exception e) {
            Log.w(TAG, "bootstrap dpkg restore failed", e);
            return false;
        }
    }

    /** Replace com.termux with com.mdauto in apt/dpkg config and in
     *  dpkg's database text files, repairing leftovers from the
     *  failed pre-v21 install attempt. Mirror URLs are untouched. */
    private static void repairConfigPaths(File prefix) {
        replaceInTree(new File(prefix, "etc/apt"));
        replaceInTree(new File(prefix, "etc/dpkg"));
        replaceInTree(new File(prefix, "var/lib/dpkg/info"));
        replaceInTree(new File(prefix, "var/lib/dpkg/alternatives"));
        replaceInFile(new File(prefix, "var/lib/dpkg/status"));
        replaceInFile(new File(prefix, "var/lib/dpkg/diversions"));
    }

    private static void replaceInTree(File dir) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File kid : kids) {
            if (kid.isDirectory()) replaceInTree(kid);
            else if (kid.isFile()) replaceInFile(kid);
        }
    }

    private static void replaceInFile(File file) {
        try {
            if (!file.isFile() || file.length() > 8 * 1024 * 1024) return;
            byte[] data = readBytes(file);
            if (data == null) return;
            for (int i = 0; i < Math.min(data.length, 8192); i++) {
                if (data[i] == 0) return; // binary: leave it alone
            }
            String text = new String(data, "UTF-8");
            if (!text.contains("com.termux")) return;
            byte[] fixed = text.replace("com.termux", "com.mdauto")
                    .getBytes("UTF-8");
            FileOutputStream out = new FileOutputStream(file);
            try {
                out.write(fixed);
            } finally {
                out.close();
            }
        } catch (Exception e) {
            Log.w(TAG, "config path repair failed for " + file, e);
        }
    }

    private static void scrubBranding(File prefix) throws Exception {
        File motd = new File(prefix, "etc/motd");
        String motdText = readText(motd);
        if (motdText == null || motdText.contains("Termux")
                || motdText.contains("termux")) {
            writeIfDifferent(motd, MOTD, 0600);
        }
        File motdSh = new File(prefix, "etc/motd.sh");
        String motdShText = readText(motdSh);
        if (motdShText == null || motdShText.contains("Termux")) {
            writeIfDifferent(motdSh, MOTD_SH, 0700);
        }
        File playstore = new File(prefix, "etc/motd-playstore");
        String playstoreText = readText(playstore);
        if (playstoreText != null && playstoreText.contains("Termux")) {
            writeIfDifferent(playstore, MOTD, 0600);
        }
        File pkg = new File(prefix, "bin/pkg");
        String pkgText = readText(pkg);
        if (pkgText != null) {
            String fixed = pkgText
                    .replace("running 'termux-change-repo'",
                            "running 'mdauto-change-repo'")
                    .replace("Termux-PKG/2.0 mirror-checker"
                                    + " (termux-tools 1.45.0) Termux (",
                            "MDAuto-PKG/2.0 mirror-checker MDAuto (");
            if (!fixed.equals(pkgText)) {
                writeIfDifferent(pkg, fixed, 0700);
            }
        }
        writeIfDifferent(new File(prefix, "bin/mdauto-change-repo"),
                CHANGE_REPO, 0700);
    }

    private static boolean isElf(File file) {
        try {
            if (!file.isFile() || file.length() < 4) return false;
            FileInputStream in = new FileInputStream(file);
            try {
                return in.read() == 0x7F && in.read() == 'E'
                        && in.read() == 'L' && in.read() == 'F';
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return false;
        }
    }

    private static byte[] readBytes(File file) {
        try {
            ByteArrayOutputStream sink = new ByteArrayOutputStream();
            FileInputStream in = new FileInputStream(file);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) sink.write(buf, 0, n);
            } finally {
                in.close();
            }
            return sink.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private static String readText(File file) {
        byte[] data = readBytes(file);
        if (data == null) return null;
        try {
            return new String(data, "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeIfDifferent(File file, String content,
                                         int mode) throws Exception {
        String existing = readText(file);
        if (content.equals(existing)) {
            chmod(file, mode);
            return;
        }
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, file.getName() + ".mdauto-tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            out.write(content.getBytes("UTF-8"));
        } finally {
            out.close();
        }
        chmod(tmp, mode);
        if (file.exists() && !file.delete()) {
            tmp.delete();
            throw new IOException("cannot replace " + file);
        }
        if (!tmp.renameTo(file)) {
            tmp.delete();
            throw new IOException("cannot install " + file);
        }
        chmod(file, mode);
    }

    private static void chmod(File file, int mode) {
        try {
            Os.chmod(file.getAbsolutePath(), mode);
        } catch (Exception e) {
            file.setExecutable(true, true);
        }
    }
}

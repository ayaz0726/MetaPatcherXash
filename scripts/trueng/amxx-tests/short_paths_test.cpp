#include "TruengShortPath.h"
#include <cassert>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <sys/stat.h>
#include <unistd.h>
int main() {
    char folder[] = "/tmp/trueng-shortpath-XXXXXX";
    const char *tmp = mkdtemp(folder);
    assert(tmp);
    const std::string base = tmp, actual = base + "/original-long-storage-directory";
    const std::string other = base + "/different", alias = base + "/s";
    assert(mkdir(actual.c_str(), 0700) == 0);
    assert(mkdir(other.c_str(), 0700) == 0);
    assert(symlink(actual.c_str(), alias.c_str()) == 0);
    const std::string path = actual + "/configs";
    assert(mkdir(path.c_str(), 0700) == 0);
    assert(TruengShortPath::VerifiedAlias(path.c_str(), (actual + "/").c_str(), (alias + "/").c_str()) == alias + "/configs");
    assert(TruengShortPath::VerifiedAlias(path.c_str(), (actual + "/").c_str(), (other + "/").c_str()).empty());
    assert(TruengShortPath::VerifiedAlias((actual + "/missing").c_str(), (actual + "/").c_str(), (alias + "/").c_str()).empty());
    assert(TruengShortPath::ForPawnLocalInfo("amxx_cfg", path.c_str()).empty());
    assert(unlink(alias.c_str()) == 0);
    assert(rmdir(path.c_str()) == 0);
    assert(rmdir(actual.c_str()) == 0);
    assert(rmdir(other.c_str()) == 0);
    assert(rmdir(base.c_str()) == 0);
    puts("Short path safety tests passed.");
}

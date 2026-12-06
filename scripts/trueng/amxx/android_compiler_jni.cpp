#include <jni.h>
#include <unistd.h>
#include <fcntl.h>
#include <cstdio>
#include <mutex>
#include <string>

int trueng_amxxpc_main(int argc, char **argv);

namespace {
std::mutex compileMutex;
std::string fromJava(JNIEnv *env, jstring value) {
    if (!value) return {};
    const char *chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
std::string readLog(const std::string &path) {
    FILE *input = fopen(path.c_str(), "rb");
    if (!input) return "Compiler output could not be read.";
    std::string result;
    char buffer[2048];
    size_t count;
    while (result.size() < 120000 && (count = fread(buffer, 1, sizeof(buffer), input)) > 0)
        result.append(buffer, count);
    fclose(input);
    return result;
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_su_xash_engine_model_AmxxCompiler_compileNative(
    JNIEnv *env, jobject, jstring source, jstring include, jstring output, jstring logPath) {
    const std::string in = fromJava(env, source);
    const std::string inc = fromJava(env, include);
    const std::string out = fromJava(env, output);
    const std::string log = fromJava(env, logPath);
    if (in.empty() || inc.empty() || out.empty() || log.empty())
        return env->NewStringUTF("Compiler arguments are incomplete.");
    std::lock_guard<std::mutex> lock(compileMutex);
    const int fd = open(log.c_str(), O_CREAT | O_TRUNC | O_WRONLY | O_CLOEXEC, 0600);
    if (fd < 0) return env->NewStringUTF("Compiler output file is not writable.");
    fflush(nullptr);
    const int stdoutSave = dup(STDOUT_FILENO);
    const int stderrSave = dup(STDERR_FILENO);
    if (stdoutSave < 0 || stderrSave < 0 || dup2(fd, STDOUT_FILENO) < 0 ||
        dup2(fd, STDERR_FILENO) < 0) {
        if (stdoutSave >= 0) { dup2(stdoutSave, STDOUT_FILENO); close(stdoutSave); }
        if (stderrSave >= 0) { dup2(stderrSave, STDERR_FILENO); close(stderrSave); }
        close(fd);
        return env->NewStringUTF("Compiler output capture failed.");
    }
    close(fd);
    std::string includeFlag = "-i" + inc, outputFlag = "-o" + out;
    char name[] = "amxxpc";
    char *args[] = {name, const_cast<char *>(in.c_str()),
                    includeFlag.data(), outputFlag.data(), nullptr};
    const int exitCode = trueng_amxxpc_main(4, args);
    fflush(nullptr);
    dup2(stdoutSave, STDOUT_FILENO);
    dup2(stderrSave, STDERR_FILENO);
    close(stdoutSave);
    close(stderrSave);
    std::string diagnostics = readLog(log);
    if (exitCode) diagnostics += "\nCompiler returned " + std::to_string(exitCode);
    if (diagnostics.empty()) diagnostics = exitCode ? "Compile failed." : "Done.";
    if (diagnostics.size() > 120000) diagnostics.resize(120000);
    return env->NewStringUTF(diagnostics.c_str());
}

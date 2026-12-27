#include <jni.h>
#include <algorithm>
#include <atomic>
#include <cstring>
#include <memory>
#include <mutex>
#include <sstream>
#include <string>
#include <string_view>

#include "attacks.h"
#include "engine.h"
#include "misc.h"
#include "movegen.h"
#include "position.h"
#include "score.h"
#include "search.h"
#include "tune.h"
#include "types.h"
#include "uci.h"

namespace {

std::mutex gEngineMutex;
std::once_flag gInitOnce;
std::unique_ptr<Stockfish::Engine> gEngine;
std::atomic<bool> gCancelRequested{false};

constexpr int MAX_PV = 5;

struct LineData {
    std::string bestMove;
    std::string pv;
    int32_t depth = 0;
    int32_t scoreCP = 0;
    bool isMate = false;
    int32_t mateIn = 0;
    bool valid = false;
};

template<typename... Ts>
struct SFOverload : Ts... {
    using Ts::operator()...;
};
template<typename... Ts>
SFOverload(Ts...) -> SFOverload<Ts...>;

std::string extractFirstMove(std::string_view pv) {
    while (!pv.empty() && pv.front() == ' ') pv.remove_prefix(1);
    size_t sp = pv.find(' ');
    return std::string((sp == std::string_view::npos) ? pv : pv.substr(0, sp));
}

void decodeScore(const Stockfish::Score &s, int32_t &outCP, bool &outIsMate, int32_t &outMateIn) {
    outCP = 0;
    outIsMate = false;
    outMateIn = 0;
    constexpr int TB_CP = 20000;
    s.visit(SFOverload{
        [&](Stockfish::Score::Mate mate) {
            outIsMate = true;
            outMateIn = (mate.plies > 0 ? (mate.plies + 1) : mate.plies) / 2;
            outCP = (outMateIn >= 0) ? 30000 : -30000;
        },
        [&](Stockfish::Score::Tablebase tb) {
            outIsMate = false;
            outCP = (tb.win ? TB_CP : -TB_CP) - tb.plies;
        },
        [&](Stockfish::Score::InternalUnits units) {
            outIsMate = false;
            outCP = units.value;
        }
    });
}

void ensureEngineInitialized() {
    std::call_once(gInitOnce, []() {
        Stockfish::Attacks::init();
        Stockfish::Position::init();
        gEngine = std::make_unique<Stockfish::Engine>();
        Stockfish::Tune::init(gEngine->get_options());
        gEngine->set_on_iter([](const Stockfish::Engine::InfoIter &) {});
        gEngine->set_on_start([]() {});
        gEngine->set_on_verify_network([](std::string_view) {});
    });
}

void setOptionLocked(const std::string &name, int value) {
    if (!gEngine) return;
    std::istringstream ss("name " + name + " value " + std::to_string(value));
    gEngine->get_options().setoption(ss);
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_ldmraerher_chessreview_engine_StockfishBridge_nativeInit(
        JNIEnv *, jobject, jint threads, jint hashMB) {
    ensureEngineInitialized();
    if (threads < 1) threads = 1;
    if (threads > 4) threads = 4;
    if (hashMB < 16) hashMB = 16;
    if (hashMB > 128) hashMB = 128;

    std::lock_guard<std::mutex> lk(gEngineMutex);
    gEngine->wait_for_search_finished();
    setOptionLocked("Threads", threads);
    setOptionLocked("Hash", hashMB);
}

JNIEXPORT void JNICALL
Java_com_ldmraerher_chessreview_engine_StockfishBridge_nativeNewGame(JNIEnv *, jobject) {
    ensureEngineInitialized();
    std::lock_guard<std::mutex> lk(gEngineMutex);
    gEngine->search_clear();
}

JNIEXPORT void JNICALL
Java_com_ldmraerher_chessreview_engine_StockfishBridge_nativeStop(JNIEnv *, jobject) {
    gCancelRequested.store(true, std::memory_order_release);
    if (gEngine) {
        gEngine->stop();
    }
}

JNIEXPORT jboolean JNICALL
Java_com_ldmraerher_chessreview_engine_StockfishBridge_nativeFenLegal(
        JNIEnv *env, jobject, jstring jFen) {
    if (!jFen) return JNI_FALSE;
    ensureEngineInitialized();

    const char *raw = env->GetStringUTFChars(jFen, nullptr);
    std::string fen(raw ? raw : "");
    env->ReleaseStringUTFChars(jFen, raw);

    Stockfish::Position pos;
    Stockfish::StateInfo si;
    auto err = pos.set(fen, false, &si);
    if (err.has_value()) return JNI_FALSE;
    if (!pos.pieces(Stockfish::WHITE, Stockfish::KING) ||
        !pos.pieces(Stockfish::BLACK, Stockfish::KING)) {
        return JNI_FALSE;
    }
    Stockfish::Color us = pos.side_to_move();
    Stockfish::Square oppKing = pos.square<Stockfish::KING>(~us);
    if (pos.attackers_to(oppKing) & pos.pieces(us)) return JNI_FALSE;
    return JNI_TRUE;
}

// Returns pipe-delimited string:
// OK|<terminal:0/1>|<checkmate:0/1>|<stalemate:0/1>|<cancelled:0/1>|<count>\n
// followed by lines: bestMove|depth|scoreCP|isMate:0/1|mateIn|pv
JNIEXPORT jstring JNICALL
Java_com_ldmraerher_chessreview_engine_StockfishBridge_nativeAnalyzeFen(
        JNIEnv *env, jobject, jstring jFen, jint depth, jint movetimeMs, jint multipv) {
    if (!jFen) return env->NewStringUTF("ERR");
    ensureEngineInitialized();

    const char *raw = env->GetStringUTFChars(jFen, nullptr);
    std::string fen(raw ? raw : "");
    env->ReleaseStringUTFChars(jFen, raw);

    if (depth < 1) depth = 1;
    if (depth > 30) depth = 30;
    if (multipv < 1) multipv = 1;
    if (multipv > MAX_PV) multipv = MAX_PV;

    std::lock_guard<std::mutex> lk(gEngineMutex);
    gCancelRequested.store(false, std::memory_order_release);

    {
        Stockfish::Position pos;
        Stockfish::StateInfo si;
        auto err = pos.set(fen, false, &si);
        if (err.has_value()) {
            return env->NewStringUTF("ERR");
        }
        Stockfish::MoveList<Stockfish::LEGAL> legalMoves(pos);
        if (legalMoves.size() == 0) {
            bool isMate = (pos.checkers() != 0);
            std::string out = "OK|1|" + std::string(isMate ? "1" : "0") + "|" +
                              std::string(isMate ? "0" : "1") + "|0|0\n";
            return env->NewStringUTF(out.c_str());
        }
    }

    auto posErr = gEngine->set_position(fen, {});
    if (posErr.has_value()) {
        return env->NewStringUTF("ERR");
    }

    setOptionLocked("MultiPV", multipv);

    LineData lines[MAX_PV];
    std::mutex cbMutex;
    std::string fallbackBestMove;

    gEngine->set_on_update_no_moves([&](const Stockfish::Engine::InfoShort &info) {
        std::lock_guard<std::mutex> cblk(cbMutex);
        if (!lines[0].valid || info.depth >= lines[0].depth) {
            lines[0].depth = info.depth;
            decodeScore(info.score, lines[0].scoreCP, lines[0].isMate, lines[0].mateIn);
            lines[0].valid = true;
        }
    });

    gEngine->set_on_update_full([&](const Stockfish::Engine::InfoFull &info) {
        if (info.multiPV < 1 || info.multiPV > static_cast<Stockfish::usize>(multipv)) return;
        size_t idx = static_cast<size_t>(info.multiPV - 1);
        std::lock_guard<std::mutex> cblk(cbMutex);
        if (!lines[idx].valid || info.depth >= lines[idx].depth) {
            lines[idx].depth = info.depth;
            decodeScore(info.score, lines[idx].scoreCP, lines[idx].isMate, lines[idx].mateIn);
            lines[idx].pv = std::string(info.pv);
            lines[idx].bestMove = extractFirstMove(info.pv);
            lines[idx].valid = true;
        }
    });

    gEngine->set_on_bestmove([&](std::string_view bm, std::string_view) {
        std::lock_guard<std::mutex> cblk(cbMutex);
        fallbackBestMove = std::string(bm);
    });

    Stockfish::Search::LimitsType limits;
    limits.startTime = Stockfish::now();
    limits.depth = depth;
    if (movetimeMs > 0) {
        limits.movetime = movetimeMs;
    }

    gEngine->go(limits);
    gEngine->wait_for_search_finished();

    bool cancelled = gCancelRequested.load(std::memory_order_acquire);

    int count = 0;
    for (int i = 0; i < multipv; i++) {
        if (lines[i].valid && !lines[i].bestMove.empty()) {
            count++;
        } else {
            break;
        }
    }

    if (count == 0 && !fallbackBestMove.empty() && fallbackBestMove != "(none)") {
        lines[0].bestMove = fallbackBestMove;
        lines[0].pv = fallbackBestMove;
        lines[0].valid = true;
        count = 1;
    }

    if (count == 0) {
        return env->NewStringUTF("ERR");
    }

    std::ostringstream oss;
    oss << "OK|0|0|0|" << (cancelled ? 1 : 0) << "|" << count << "\n";
    for (int i = 0; i < count; i++) {
        oss << lines[i].bestMove << "|"
            << lines[i].depth << "|"
            << lines[i].scoreCP << "|"
            << (lines[i].isMate ? 1 : 0) << "|"
            << lines[i].mateIn << "|"
            << lines[i].pv << "\n";
    }
    return env->NewStringUTF(oss.str().c_str());
}

} // extern "C"

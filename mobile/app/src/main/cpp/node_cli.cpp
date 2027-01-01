// Minimal Friday-owned Node.js CLI entry point.
// Node's Android libnode is built and pinned by the OmniRoute runtime preparation step.
#include <node.h>

int main(int argc, char* argv[]) {
    return node::Start(argc, argv);
}

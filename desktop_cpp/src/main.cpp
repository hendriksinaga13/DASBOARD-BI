#include "ui/MainWindow.h"

#include <QApplication>

int main(int argc, char* argv[]) {
    QApplication app(argc, argv);
    app.setApplicationName(QStringLiteral("M245SalesIntelligence"));
    app.setOrganizationName(QStringLiteral("M245BI"));
    app.setApplicationVersion(QStringLiteral("6.19.0"));

    m245::MainWindow window;
    window.show();
    return app.exec();
}

CREATE TABLE noticias_municipales (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    titulo VARCHAR(150) NOT NULL,
    categoria VARCHAR(30) NOT NULL,
    texto VARCHAR(3000) NOT NULL,
    imagen MEDIUMTEXT NOT NULL,
    fecha DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO noticias_municipales (titulo, categoria, texto, imagen, fecha) VALUES
('Inscripciones abiertas: Torneo Comunal de Tenis 2026', 'Comunidad',
 'Únete al torneo anual que reúne a los mejores exponentes locales. Categorías todo competidor y senior.',
 '/img/ConcursoTenis.jpg', '2026-09-05'),
('Nuevas luminarias LED en multicanchas', 'Infraestructura',
 'Hemos actualizado el sistema de iluminación en 3 de nuestras multicanchas para mejorar la experiencia nocturna.',
 '/img/LuminariaLedCancha.jpg', '2026-09-01'),
('Nuevos talleres de fútbol formativo', 'Talleres',
 'La corporación abre cupos limitados para talleres formativos orientados a niños y niñas entre 8 y 12 años.',
 '/img/TallerFutbol.jpg', '2026-08-28');

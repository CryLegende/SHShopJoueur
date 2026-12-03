"""Génère les fichiers d'assets de SHShopJoueur depuis le client 26.3 installé (%APPDATA%/.minecraft) :
noms.yml et noms-anglais.yml (noms des objets, copiés aussi dans SHCoffres), largeurs.yml (avance de chaque lettre de la police du jeu), icones.yml (objet -> sprite).

usage : python assets.py [dossier de sortie]   (par défaut : src/main/resources/assets du plugin)
"""
import io
import json
import os
import sys
import zipfile

from PIL import Image

VERSION = '26.3'
MC = os.path.join(os.environ['APPDATA'], '.minecraft')
SORTIE = sys.argv[1] if len(sys.argv) > 1 else r'C:\Users\Cry\Desktop\SkyHand\Plugins\SHShopJoueur\src\main\resources\assets'
# Autres plugins qui cherchent des objets par leur nom : ils reçoivent les mêmes noms.yml et noms-anglais.yml.
COPIES_NOMS = [] if len(sys.argv) > 1 else [r'C:\Users\Cry\Desktop\SkyHand\Plugins\SHCoffres\src\main\resources\assets']

jar = zipfile.ZipFile(os.path.join(MC, 'versions', VERSION, VERSION + '.jar'))
index_id = json.load(open(os.path.join(MC, 'versions', VERSION, VERSION + '.json'), encoding='utf-8'))['assetIndex']['id']
index = json.load(open(os.path.join(MC, 'assets', 'indexes', index_id + '.json'), encoding='utf-8'))['objects']


def objet_asset(nom):
    h = index[nom]['hash']
    return open(os.path.join(MC, 'assets', 'objects', h[:2], h), 'rb').read()


def lire_jar(chemin):
    return jar.read(chemin)


def json_jar(chemin):
    return json.loads(lire_jar(chemin).decode('utf-8'))


def chaine(s):
    return json.dumps(s, ensure_ascii=False)


# ---------------------------------------------------------------- noms français et anglais
def tables(langue):
    objets, enchantements, effets, creatures, potions = {}, {}, {}, {}, {}
    for cle, valeur in langue.items():
        morceaux = cle.split('.')
        if len(morceaux) == 3 and morceaux[1] == 'minecraft':
            genre, nom = morceaux[0], morceaux[2]
            if genre == 'block':
                objets.setdefault(nom, valeur)
            elif genre == 'item':
                objets[nom] = valeur
            elif genre == 'enchantment':
                enchantements[nom] = valeur
            elif genre == 'effect':
                effets[nom] = valeur
            elif genre == 'entity':
                creatures[nom] = valeur
        elif cle.startswith('item.minecraft.potion.effect.'):
            potions['potion.' + cle.rsplit('.', 1)[1]] = valeur
        elif cle.startswith('item.minecraft.splash_potion.effect.'):
            potions['splash_potion.' + cle.rsplit('.', 1)[1]] = valeur
        elif cle.startswith('item.minecraft.lingering_potion.effect.'):
            potions['lingering_potion.' + cle.rsplit('.', 1)[1]] = valeur
        elif cle.startswith('item.minecraft.tipped_arrow.effect.'):
            potions['tipped_arrow.' + cle.rsplit('.', 1)[1]] = valeur
    return (('objets', objets), ('enchantements', enchantements), ('effets', effets), ('creatures', creatures),
            ('potions', potions))


def ecrire_noms(dossier, fichier, entete, langue):
    os.makedirs(dossier, exist_ok=True)
    with open(os.path.join(dossier, fichier), 'w', encoding='utf-8') as f:
        f.write(entete)
        for titre, table in tables(langue):
            f.write(titre + ':\n')
            for k in sorted(table):
                f.write('  ' + chaine(k) + ': ' + chaine(table[k]) + '\n')


fr = json.loads(objet_asset('minecraft/lang/fr_fr.json').decode('utf-8'))
en = json_jar('assets/minecraft/lang/en_us.json')
for dossier in [SORTIE] + COPIES_NOMS:
    ecrire_noms(dossier, 'noms.yml', '# Noms français des objets du jeu (' + VERSION + '), lus dans les fichiers du client.\n'
                '# Le staff peut changer un nom ici ; « python _tools/shopjoueur/assets.py » régénère le fichier.\n', fr)
    ecrire_noms(dossier, 'noms-anglais.yml', '# Noms anglais des objets du jeu (' + VERSION + '), lus dans les fichiers du client.\n'
                '# Le staff peut changer un nom ici ; « python _tools/shopjoueur/assets.py » régénère le fichier.\n', en)

# ---------------------------------------------------------------- largeurs des lettres
largeurs = {}


def fournisseurs(id_police):
    espace, nom = id_police.split(':') if ':' in id_police else ('minecraft', id_police)
    return json_jar('assets/' + espace + '/font/' + nom + '.json')['providers']


def bitmap(p):
    espace, fichier = p['file'].split(':') if ':' in p['file'] else ('minecraft', p['file'])
    image = Image.open(io.BytesIO(lire_jar('assets/' + espace + '/textures/' + fichier))).convert('RGBA')
    lignes = p['chars']
    hauteur_case = image.height // len(lignes)
    largeur_case = image.width // max(len(l) for l in lignes)
    echelle = p.get('height', 8) / hauteur_case
    for r, ligne in enumerate(lignes):
        for c, car in enumerate(ligne):
            if car in largeurs or car == '\u0000':
                continue
            x0, y0 = c * largeur_case, r * hauteur_case
            droite = -1
            for x in range(largeur_case - 1, -1, -1):
                if any(image.getpixel((x0 + x, y0 + y))[3] != 0 for y in range(hauteur_case)):
                    droite = x
                    break
            largeurs[car] = int(0.5 + (droite + 1) * echelle) + 1


def parcourir(id_police):
    for p in fournisseurs(id_police):
        if p['type'] == 'reference':
            parcourir(p['id'])
        elif p['type'] == 'space':
            for car, avance in p['advances'].items():
                largeurs.setdefault(car, int(avance))
        elif p['type'] == 'bitmap':
            bitmap(p)


parcourir('minecraft:default')
par_largeur = {}
for car, l in largeurs.items():
    par_largeur.setdefault(l, []).append(car)
with open(os.path.join(SORTIE, 'largeurs.yml'), 'w', encoding='utf-8') as f:
    f.write('# Avance en pixels de chaque lettre de la police du jeu (' + VERSION + '), lettre comprise l\'espace qui suit.\n')
    f.write('# Une lettre absente compte pour « autre » (police unifont). En gras : un pixel de plus.\n')
    f.write('autre: 9\n')
    f.write('largeurs:\n')
    for l in sorted(par_largeur):
        f.write('  ' + chaine(str(l)) + ': ' + chaine(''.join(sorted(par_largeur[l]))) + '\n')

# ---------------------------------------------------------------- icônes
modeles = {}


def modele(nom):
    if nom in modeles:
        return modeles[nom]
    espace, chemin = nom.split(':') if ':' in nom else ('minecraft', nom)
    try:
        m = json_jar('assets/' + espace + '/models/' + chemin + '.json')
    except KeyError:
        m = {}
    textures = {}
    if 'parent' in m:
        textures.update(modele(m['parent'])[1])
    textures.update(m.get('textures', {}))
    modeles[nom] = (m, textures)
    return modeles[nom]


def resoudre(textures, valeur, profondeur=0):
    while isinstance(valeur, str) and valeur.startswith('#') and profondeur < 10:
        valeur = textures.get(valeur[1:])
        profondeur += 1
    if isinstance(valeur, dict):
        valeur = valeur.get('sprite')
    if isinstance(valeur, str) and ':' not in valeur:
        valeur = 'minecraft:' + valeur
    return valeur


PRIORITE = ['layer0', 'all', 'side', 'front', 'top', 'end', 'texture', 'cross', 'plant', 'pattern', 'particle']


def premier_modele(definition):
    if isinstance(definition, dict):
        if definition.get('type') in ('minecraft:model', 'model') and isinstance(definition.get('model'), str):
            return definition['model']
        if 'base' in definition and isinstance(definition['base'], str):
            return definition['base']
        for cle in ('model', 'fallback', 'on_false', 'on_true', 'cases', 'entries'):
            if cle in definition:
                trouve = premier_modele(definition[cle])
                if trouve:
                    return trouve
        for v in definition.values():
            trouve = premier_modele(v)
            if trouve:
                return trouve
    elif isinstance(definition, list):
        for v in definition:
            trouve = premier_modele(v)
            if trouve:
                return trouve
    return None


icones = {}
for nom in jar.namelist():
    if not nom.startswith('assets/minecraft/items/') or not nom.endswith('.json'):
        continue
    objet = nom[len('assets/minecraft/items/'):-len('.json')]
    nom_modele = premier_modele(json_jar(nom).get('model'))
    if not nom_modele:
        continue
    _, textures = modele(nom_modele)
    sprite = None
    for cle in PRIORITE:
        if cle in textures:
            sprite = resoudre(textures, textures[cle])
            if sprite:
                break
    if not sprite and textures:
        sprite = resoudre(textures, next(iter(textures.values())))
    if not sprite:
        continue
    chemin = sprite.split(':', 1)[1]
    if chemin.startswith('item/'):
        icones[objet] = ('items', sprite)
    elif chemin.startswith('block/'):
        icones[objet] = ('blocks', sprite)

with open(os.path.join(SORTIE, 'icones.yml'), 'w', encoding='utf-8') as f:
    f.write('# Icône de chaque objet sur les étiquettes : atlas du jeu (items ou blocks) et sprite (' + VERSION + ').\n')
    f.write('# Un objet absent n\'a pas d\'icône ; le staff peut en donner une autre ici.\n')
    for objet in sorted(icones):
        atlas, sprite = icones[objet]
        f.write(objet + ': ' + chaine('minecraft:' + atlas + ' ' + sprite) + '\n')

noms_fr = dict(tables(fr))
noms_en = dict(tables(en))
print('noms', len(noms_fr['objets']), 'enchantements', len(noms_fr['enchantements']), 'effets', len(noms_fr['effets']),
      'créatures', len(noms_fr['creatures']), 'potions', len(noms_fr['potions']), '| anglais', len(noms_en['objets']),
      '| lettres', len(largeurs), '| icônes', len(icones))
for car in 'aiW ●○…✎é0':
    print(repr(car), largeurs.get(car))
print('dirt', icones.get('dirt'), '| diamond', icones.get('diamond'), '| spawner', icones.get('spawner'), '| chest', icones.get('chest'),
      '| player_head', icones.get('player_head'))
print('Terre ?', noms_fr['objets'].get('dirt'), '| Dirt ?', noms_en['objets'].get('dirt'), '| Raccommodage ?', noms_fr['enchantements'].get('mending'),
      '| Squelette ?', noms_fr['creatures'].get('skeleton'))
